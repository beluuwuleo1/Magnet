package app.magnet.chat.ui.chat.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CompactAgentModelLabelTest {
    @Test fun `MiniMax model names are shortened only for display`() {
        assertEquals("M3", compactAgentModelLabel("minimax-m3"))
        assertEquals("M3", compactAgentModelLabel("MiniMax/MiniMax-M3-preview"))
        assertEquals("M2.5", compactAgentModelLabel("minimax/minimax-m2.5-highspeed"))
        assertEquals("M3", compactAgentModelLabel("minimax-m3.abc"))
        assertEquals("gpt-5.4", compactAgentModelLabel("openai/gpt-5.4"))
        assertEquals("my-minimax-m3", compactAgentModelLabel("my-minimax-m3"))
    }
}
