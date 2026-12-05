package io.github.mewshiam.starclient.protocol

import com.github.manevolent.ts3j.identity.LocalIdentity
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

object Ts3IdentityCodec {
    fun generate(securityLevel: Int = 10): String =
        LocalIdentity.generateNew(securityLevel).export()

    fun extractUniqueId(material: String): String? =
        runCatching { decode(material).uid.toBase64() }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }

    internal fun decode(material: String): LocalIdentity =
        ByteArrayInputStream(material.toByteArray(StandardCharsets.UTF_8)).use(LocalIdentity::read)
}
