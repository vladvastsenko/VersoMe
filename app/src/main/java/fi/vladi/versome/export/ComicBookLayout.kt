package fi.vladi.versome.export

/** Integer point-based pagination. Preserves scene order and never cuts panels. */
object ComicBookLayout {
    fun paginate(heights: List<Int>, available: Int, gap: Int): List<List<Int>> {
        require(available > 0 && gap >= 0)
        require(heights.isNotEmpty() && heights.all { it in 1..available })
        val pages = mutableListOf<List<Int>>()
        var page = mutableListOf<Int>()
        var used = 0
        heights.forEachIndexed { index,height ->
            if(page.isNotEmpty() && used.toLong()+gap+height > available) {
                pages += page.toList()
                page = mutableListOf()
                used = 0
            }
            if(page.isNotEmpty()) used += gap
            page += index
            used += height
        }
        if(page.isNotEmpty())pages += page.toList()
        return pages
    }
}
