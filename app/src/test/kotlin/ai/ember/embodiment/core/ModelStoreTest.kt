package ai.ember.embodiment.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelStoreTest {
    @Test fun safeNameStripsPathsAndOddCharacters() {
        assertEquals("gemma.task", ModelStore.safeName("../../etc/gemma.task"))
        assertEquals("a_b.gguf", ModelStore.safeName("a b.gguf"))
        assertEquals("model", ModelStore.safeName("..."))
    }

    @Test fun onlyModelExtensionsAllowed() {
        assertTrue("litertlm" in ModelStore.ALLOWED)
        assertFalse("apk" in ModelStore.ALLOWED)
    }

    @Test fun slotLookupDefaultsToPrimary() {
        assertEquals(ModelSlot.PRIMARY, ModelSlot.fromId("nonsense"))
        assertEquals(ModelSlot.FALLBACK, ModelSlot.fromId("fallback"))
    }
}
