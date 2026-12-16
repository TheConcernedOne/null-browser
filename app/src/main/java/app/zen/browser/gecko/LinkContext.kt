package app.zen.browser.gecko

data class LinkContext(val linkUri: String?, val srcUri: String?, val title: String?, val altText: String?)
data class FindResult(val current: Int = 0, val total: Int = 0, val found: Boolean = false)
