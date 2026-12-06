package com.evacqr.core.transport

import com.evacqr.core.serialization.EvacqrDecoder

/** Ожидаемые хост и путь; приложение принимает только свой домен (App Links). */
data class LinkPolicy(val host: String, val path: String = "/q") {
    init {
        require(host == host.lowercase() && host.isNotEmpty() && '/' !in host && ':' !in host && '@' !in host)
        require(path.startsWith("/"))
    }
}

class DeepLinkException(message: String) : Exception(message)

/**
 * Разбор `https://<host><path>?d=<BASE64URL>` по spec/docs/DEEP_LINK_SPECIFICATION.md.
 * Разбирается исходная строка, а не android.net.Uri: Uri мягко относится к повторам параметров,
 * процентному кодированию и фрагментам, а здесь любые отклонения запрещены.
 */
object DeepLink {
    /** Верхняя граница длины Base64URL для 65 548 байт пакета: ceil(65548 * 4 / 3). */
    private const val MAX_ENCODED_LEN = (EvacqrDecoder.MAX_PACKAGE * 4 + 2) / 3
    private const val PREFIX = "https://"

    /** Возвращает байты пакета. Содержимое пакета здесь не проверяется. */
    fun extractPackageBytes(url: String, policy: LinkPolicy): ByteArray {
        fun bad(m: String): Nothing = throw DeepLinkException(m)
        if (url.length > MAX_ENCODED_LEN + 512) bad("url too long")
        if (!url.startsWith(PREFIX)) bad("scheme must be https")
        if ('#' in url) bad("fragment not allowed")
        val rest = url.substring(PREFIX.length)
        val q = rest.indexOf('?')
        if (q < 0) bad("query missing")
        val hostPath = rest.substring(0, q)
        val query = rest.substring(q + 1)
        val slash = hostPath.indexOf('/')
        if (slash < 0) bad("path missing")
        if (hostPath.substring(0, slash) != policy.host) bad("unexpected host")
        if (hostPath.substring(slash) != policy.path) bad("unexpected path")
        if (!query.startsWith("d=")) bad("parameter d expected")
        val value = query.substring(2)
        // Любые '&', '=', '%', '+' и т.п. не входят в алфавит и отклоняются ниже, что исключает лишние и повторные параметры.
        if (value.isEmpty()) bad("empty data")
        if (value.length > MAX_ENCODED_LEN) bad("data too long")
        if (!value.all(Base64Url::isAlphabetChar)) bad("data is not canonical Base64URL")
        return try {
            Base64Url.decode(value)
        } catch (e: IllegalArgumentException) {
            bad("data is not canonical Base64URL: ${e.message}")
        }
    }

    /** Сборка ссылки; нужна тестам и инструментам, приложение ею не пользуется. */
    fun build(packageBytes: ByteArray, policy: LinkPolicy) = "$PREFIX${policy.host}${policy.path}?d=${Base64Url.encode(packageBytes)}"
}
