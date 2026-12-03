package nl.carroautomotive.launcher.carplay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectionStateTest {
    @Test fun `verbonden herkennen in meldingen van zlink`() {
        assertEquals(LinkHint(true, PhoneProjection.Phone.IPHONE), LinkText.parse("ZLink", "CarPlay connected"))
        assertEquals(LinkHint(true, PhoneProjection.Phone.ANDROID), LinkText.parse("Android Auto", "Verbonden met Pixel"))
        assertEquals(LinkHint(true, null), LinkText.parse("ZLink", "已连接"))
        assertEquals(LinkHint(false, null), LinkText.parse("ZLink", "Waiting for connection"))
        assertEquals(LinkHint(false, null), LinkText.parse("CarPlay", "Disconnected"))
        assertEquals(LinkHint(false, null), LinkText.parse("ZLink", "未连接"))
    }

    @Test fun `neutrale meldingen zeggen niets`() = assertNull(LinkText.parse("ZLink", "Service running"))
}
