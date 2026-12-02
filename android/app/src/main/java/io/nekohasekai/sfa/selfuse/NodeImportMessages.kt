package io.nekohasekai.sfa.selfuse

import android.content.Context
import io.nekohasekai.sfa.R

/** Only fixed parser messages are suitable for display. Other exceptions may contain a complete link. */
internal fun nodeImportMessage(context: Context, safeMessage: String?): String = context.getString(
    when (safeMessage) {
        "Invalid link format" -> R.string.kone_link_error_format
        "The link has no server address." -> R.string.kone_link_error_server
        "Invalid link port" -> R.string.kone_link_error_port
        "Invalid user ID in the link" -> R.string.kone_link_error_user
        "The link has no password." -> R.string.kone_link_error_password
        "The link contains duplicate parameters." -> R.string.kone_link_error_duplicate
        "The link uses a transport unsupported by sing-box." -> R.string.kone_link_error_transport
        "Unrecognized link" -> R.string.kone_link_error_unknown
        "VLESS links require TLS or Reality encryption." -> R.string.kone_link_error_vless_tls
        "Unsupported VLESS flow" -> R.string.kone_link_error_flow
        "Invalid VMess link format" -> R.string.kone_link_error_vmess
        "The link uses encryption unsupported by sing-box." -> R.string.kone_link_error_encryption
        "sing-box does not support this TCP camouflage." -> R.string.kone_link_error_tcp
        "Trojan links require TLS encryption." -> R.string.kone_link_error_trojan_tls
        "Supported Shadowsocks plugins: obfs-local and v2ray-plugin." -> R.string.kone_link_error_ss_plugin
        "Hysteria2 supports only salamander obfuscation." -> R.string.kone_link_error_hy_obfs
        "Hysteria2 obfuscation has no password." -> R.string.kone_link_error_hy_pass
        "Unsupported TLS fingerprint" -> R.string.kone_link_error_tls_fp
        "The Reality link has no public key." -> R.string.kone_link_error_reality_key
        "Invalid Reality public key format" -> R.string.kone_link_error_key_format
        "Invalid Reality short ID format" -> R.string.kone_link_error_short_id
        else -> R.string.knine_import_invalid_parameters
    },
)
