package eu.junak.ttrpg.companion.core.model

/**
 * Prepares a record's Markdown for a standard renderer. Campaign text links
 * records as `[[Name]]`, `[[Name|scope]]` or `[[Name|scope:key]]`. A link that
 * resolves becomes an ordinary Markdown link to the record's web address, which
 * the app opens natively; one that does not becomes plain text. Relative media
 * and page addresses become absolute under the site's base URL.
 */
object CampaignMarkdown {
    private val wikiLink = Regex("""\[\[([^\]|\n]{1,200})(?:\|([^\]\n]{1,300}))?]]""")
    private val relativeTarget = Regex("""(]\()(/(?!/)[^)\s]*)""")
    private val markdownSpecial = Regex("""([\\\[\]*_`])""")
    private val recordAddress = Regex("""]\((/[^)\s]+)\)""")

    fun prepare(markdown: String, dataset: CampaignDataset, siteBaseUrl: String): String {
        val linked = wikiLink.replace(markdown) { match ->
            val label = match.groupValues[1].trim()
            val target = resolve(label, match.groupValues[2].trim(), dataset)
            val text = markdownSpecial.replace(label, """\\$1""")
            if (target == null) text else "[$text](${target.first.recordPath(target.second)})"
        }
        return relativeTarget.replace(linked) { it.groupValues[1] + siteBaseUrl + it.groupValues[2] }
    }

    /** The records [markdown] links to, as wiki links or record addresses, in order. */
    fun links(markdown: String, dataset: CampaignDataset): List<Pair<CampaignPage, String>> {
        if (markdown.isEmpty()) return emptyList()
        val wiki = wikiLink.findAll(markdown).mapNotNull { resolve(it.groupValues[1].trim(), it.groupValues[2].trim(), dataset) }
        val addresses = recordAddress.findAll(markdown).mapNotNull { CampaignPage.parseRecordPath(it.groupValues[1]) }
            .filter { (page, key) -> dataset.record(page.collection, key) != null }
        return (wiki + addresses).toList()
    }

    /** The page and key a wiki link points at, or null when nothing visible matches. */
    fun resolve(label: String, hint: String, dataset: CampaignDataset): Pair<CampaignPage, String>? {
        val normalizedLabel = normalizeIdentity(label)
        if (normalizedLabel.isEmpty()) return null
        val separator = hint.indexOf(':')
        if (separator != -1) {
            val page = CampaignPage.forScope(hint.substring(0, separator)) ?: return null
            val key = hint.substring(separator + 1).trim()
            return dataset.record(page.collection, key)?.let { page to it.key }
        }
        val pages = if (hint.isEmpty()) {
            CampaignPage.entries
        } else {
            listOf(CampaignPage.forScope(hint) ?: return null)
        }
        fun match(called: (CampaignPage, CampaignRecord) -> String): Pair<CampaignPage, String>? = pages.firstNotNullOfOrNull { page ->
            dataset.records(page.collection).firstOrNull { normalizeIdentity(called(page, it)) == normalizedLabel }?.let { page to it.key }
        }
        // Names win over titles in every collection.
        return match { _, record -> record.value.text("name") } ?: match { page, record -> record.linkableTitle(page) }
    }
}
