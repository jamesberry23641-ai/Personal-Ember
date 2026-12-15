package ai.ember.embodiment.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivatePackStoreTest {
    @Test fun acceptsNormalRelativePaths() {
        assertTrue(PrivatePackStore.isSafeEntryName("layers/base.png"))
        assertTrue(PrivatePackStore.isSafeEntryName("a/b/c.json"))
    }

    @Test fun rejectsZipSlipPaths() {
        assertFalse(PrivatePackStore.isSafeEntryName("../evil"))
        assertFalse(PrivatePackStore.isSafeEntryName("a/../../evil"))
        assertFalse(PrivatePackStore.isSafeEntryName("a\\..\\evil"))
        assertFalse(PrivatePackStore.isSafeEntryName("/abs/path"))
        assertFalse(PrivatePackStore.isSafeEntryName("C:/win"))
        assertFalse(PrivatePackStore.isSafeEntryName(""))
    }
}
