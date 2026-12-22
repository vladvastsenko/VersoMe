package fi.vladi.versome.export

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class ComicBookLayoutTest {
    @Test fun panelOrderAndPageBoundsArePreserved() {
        val heights=listOf(310,320,460,240,330,330)
        assertEquals(listOf(listOf(0,1),listOf(2),listOf(3,4),listOf(5)),ComicBookLayout.paginate(heights,690,12))
        repeat(400) {
            val random=Random(it)
            val h=List(random.nextInt(1,20)){random.nextInt(270,709)}
            val pages=ComicBookLayout.paginate(h,709,12)
            assertEquals(h.indices.toList(),pages.flatten())
            assertTrue(pages.all { p->p.isNotEmpty() && p.sumOf{h[it]}+12*(p.size-1)<=709 })
        }
    }

    @Test fun fitsExactlyOtherwiseStartsNewPage() {
        assertEquals(listOf(listOf(0,1)),ComicBookLayout.paginate(listOf(300,397),709,12))
        assertEquals(listOf(listOf(0),listOf(1)),ComicBookLayout.paginate(listOf(300,398),709,12))
    }

    @Test fun rejectsOversizePanelRatherThanClipping() {
        assertThrows(IllegalArgumentException::class.java){ComicBookLayout.paginate(listOf(710),709,12)}
        assertThrows(IllegalArgumentException::class.java){ComicBookLayout.paginate(emptyList(),709,12)}
    }
}
