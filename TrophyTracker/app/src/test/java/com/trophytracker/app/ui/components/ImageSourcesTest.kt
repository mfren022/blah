package com.trophytracker.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSourcesTest {
    @Test fun `http links try https first, then the original`() {
        val url = "http://psn-rsc.prod.dl.playstation.net/psn-rsc/avatar/UP0001/AV0001_xl.png"
        assertEquals(
            listOf("https://psn-rsc.prod.dl.playstation.net/psn-rsc/avatar/UP0001/AV0001_xl.png", url),
            imageSources(url),
        )
    }

    @Test fun `https links are used as they are`() {
        val url = "https://image.api.playstation.com/trophy/np/NPWR00001_00/icon.PNG"
        assertEquals(listOf(url), imageSources(url))
    }

    @Test fun `upper-case scheme and stray spaces are handled`() {
        assertEquals(
            listOf("https://static-resource.np.community.playstation.net/avatar/a.png", "HTTP://static-resource.np.community.playstation.net/avatar/a.png"),
            imageSources(" HTTP://static-resource.np.community.playstation.net/avatar/a.png "),
        )
    }

    @Test fun `missing links load nothing`() {
        assertEquals(emptyList<String>(), imageSources(null))
        assertEquals(emptyList<String>(), imageSources("  "))
    }
}
