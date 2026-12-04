package io.github.inwins.filebrowser.data

import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import java.util.Properties

object SmbShareEnumerator {
    fun list(profile: RemoteProfile): List<String> {
        if (profile.protocol != RemoteProtocol.SMB) return emptyList()
        val properties = Properties().apply {
            setProperty("jcifs.smb.client.enableSMB2", "true")
            setProperty("jcifs.smb.client.disableSMB1", "true")
            setProperty("jcifs.smb.client.useSMB2Negotiation", "true")
            setProperty("jcifs.smb.client.minVersion", "SMB202")
            setProperty("jcifs.smb.client.maxVersion", "SMB311")
            setProperty("jcifs.smb.client.signingPreferred", "false")
            setProperty("jcifs.smb.client.signingEnforced", "false")
            setProperty("jcifs.smb.client.ipcSigningEnforced", "false")
            setProperty("jcifs.smb.client.connTimeout", "20000")
            setProperty("jcifs.smb.client.responseTimeout", "30000")
            setProperty("jcifs.smb.client.soTimeout", "35000")
        }
        val base = BaseContext(PropertyConfiguration(properties))
        val context: CIFSContext = when {
            profile.guest -> base.withGuestCrendentials()
            profile.username.isBlank() -> base.withAnonymousCredentials()
            else -> base.withCredentials(
                NtlmPasswordAuthenticator(
                    profile.domain.ifBlank { null },
                    profile.username,
                    profile.password,
                )
            )
        }
        var root: SmbFile? = null
        try {
            root = SmbFile(shareUrl(profile), context)
            return normalizeShares(root.list().toList())
        } finally {
            root?.let { runCatching { it.close() } }
            runCatching { context.close() }
        }
    }

    internal fun shareUrl(profile: RemoteProfile): String {
        val host = if (profile.host.contains(':') && !profile.host.startsWith("[")) {
            "[${profile.host}]"
        } else {
            profile.host
        }
        val port = if (profile.port == 445) "" else ":${profile.port}"
        return "smb://$host$port/"
    }

    internal fun normalizeShares(names: List<String>): List<String> =
        names.asSequence()
            .map { it.trim().trimEnd('/', '\\') }
            .filter { it.isNotBlank() && !it.equals("IPC$", ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
            .toList()
}
