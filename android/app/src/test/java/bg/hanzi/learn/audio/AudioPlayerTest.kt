package bg.hanzi.learn.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioPlayerTest {

    @Test
    fun `bare filename gets audio directory prefix`() {
        assertEquals(
            "audio/ba_01afc04c9ad6.ogg",
            AudioPlayer.resolveAssetPath("ba_01afc04c9ad6.ogg"),
        )
    }

    @Test
    fun `already prefixed path is not duplicated`() {
        assertEquals(
            "audio/ba_01afc04c9ad6.ogg",
            AudioPlayer.resolveAssetPath("audio/ba_01afc04c9ad6.ogg"),
        )
    }

    @Test
    fun `leading slashes and whitespace are trimmed`() {
        assertEquals(
            "audio/ba_01afc04c9ad6.ogg",
            AudioPlayer.resolveAssetPath(" /ba_01afc04c9ad6.ogg "),
        )
        assertEquals(
            "audio/ba_01afc04c9ad6.ogg",
            AudioPlayer.resolveAssetPath("/audio/ba_01afc04c9ad6.ogg"),
        )
    }

    @Test
    fun `blank input resolves to empty string`() {
        assertEquals("", AudioPlayer.resolveAssetPath(""))
        assertEquals("", AudioPlayer.resolveAssetPath("   "))
        assertEquals("", AudioPlayer.resolveAssetPath("///"))
    }
}
