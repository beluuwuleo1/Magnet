package app.magnet.chat.ui.chat

import org.junit.Assert.*
import org.junit.Test

class VisualCommandsTest {
    @Test fun visualCommandsResolveAndKeepArgument() {
        for (command in listOf("/svg", "/design", "/interactive", "/diagram", "/chart")) {
            val result = SlashCommands.resolve("$command sample request", emptySet(), emptyMap()) { null }
            assertEquals(SlashCommands.Kind.VISUAL, result.kind)
            assertTrue(result.agentText.orEmpty().contains("sample request"))
            assertEquals(SlashCommands.Pick.Insert("$command "), SlashCommands.pick(command, "", result.kind))
        }
        assertNull(VisualCommands.instruction("/unknown"))
    }
}
