package io.github.inwins.filebrowser.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SmbShareEnumeratorTest {
    @Test
    fun normalizesShareNames() {
        assertEquals(
            listOf("Archive", "Backup", "media", "Public"),
            SmbShareEnumerator.normalizeShares(
                listOf(" Public/", "media", "IPC$", "", "Backup", "MEDIA", "  ", "Archive\\"),
            ),
        )
    }

    @Test
    fun buildsShareEnumerationUrl() {
        assertEquals(
            "smb://192.168.1.10/",
            SmbShareEnumerator.shareUrl(
                RemoteProfile(
                    id = "1",
                    name = "SMB",
                    protocol = RemoteProtocol.SMB,
                    host = "192.168.1.10",
                    port = 445,
                    rootPath = "/",
                )
            ),
        )
        assertEquals(
            "smb://192.168.1.10:1445/",
            SmbShareEnumerator.shareUrl(
                RemoteProfile(
                    id = "2",
                    name = "SMB",
                    protocol = RemoteProtocol.SMB,
                    host = "192.168.1.10",
                    port = 1445,
                    rootPath = "/",
                )
            ),
        )
        assertEquals(
            "smb://[fe80::1]:4450/",
            SmbShareEnumerator.shareUrl(
                RemoteProfile(
                    id = "3",
                    name = "SMB",
                    protocol = RemoteProtocol.SMB,
                    host = "fe80::1",
                    port = 4450,
                    rootPath = "/",
                )
            ),
        )
    }
}
