package com.zeroui.template.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Share messages must be recognized without touching the network. */
class ShareLinkTest {

    @Test
    fun detectsGalleryPackInsideShareMessage() {
        val message = "一张超清精美壁纸分享给您 请点击查收~还有更多超清壁纸等你发现！ " +
            "访问链接：http://acg.soutushenqi.com/stsq/galleryPack/PFJLPG"
        val link = NetworkWallpaper.detectShare(message)
        assertEquals("stsq", link?.type)
        assertEquals("PFJLPG", link?.id)
    }

    @Test
    fun detectsBareHttpsUrl() {
        val link = NetworkWallpaper.detectShare("https://acg.soutushenqi.com/stsq/galleryPack/AbC123")
        assertEquals("stsq", link?.type)
        assertEquals("AbC123", link?.id)
    }

    @Test
    fun detectsOtherProductTypes() {
        val link = NetworkWallpaper.detectShare("https://example.com/yqbz/galleryPack/X9y8Z7")
        assertEquals("yqbz", link?.type)
        assertEquals("X9y8Z7", link?.id)
    }

    @Test
    fun ignoresPlainImageUrls() {
        assertNull(NetworkWallpaper.detectShare("https://picsum.photos/1080/2340"))
        assertNull(
            NetworkWallpaper.detectShare(
                "https://wp.upx8.com/api.php?resolution=1080x2340\nhttps://example.com/a.jpg",
            ),
        )
    }

    @Test
    fun ignoresEmptyAndRandomText() {
        assertNull(NetworkWallpaper.detectShare(""))
        assertNull(NetworkWallpaper.detectShare("just some words with http://but.no/path here"))
    }
}
