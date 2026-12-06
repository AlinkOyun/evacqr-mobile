package com.evacqr.domain.usecase

import com.evacqr.core.serialization.ErrorCategory
import com.evacqr.core.serialization.EvacqrDecoder
import com.evacqr.core.serialization.EvacqrException
import com.evacqr.core.transport.DeepLink
import com.evacqr.core.transport.DeepLinkException
import com.evacqr.core.transport.LinkPolicy
import com.evacqr.domain.model.EvacqrPackage

/** Что приложение предлагает пользователю при отказе (spec/docs/ERROR_HANDLING.md, «Поведение приложения»). */
enum class Advice { RESCAN, UPDATE_APP, CONTACT_ADMIN }

sealed interface OpenResult {
    data class Success(val pkg: EvacqrPackage) : OpenResult

    /** [detail] только для журнала, пользователю не показывается. */
    data class Failure(val advice: Advice, val category: ErrorCategory?, val detail: String) : OpenResult
}

/** Ссылка -> проверенный пакет или отказ. Никакого частичного результата. Не использует сеть. */
class OpenEvacqrLink(private val policy: LinkPolicy) {
    operator fun invoke(url: String?): OpenResult {
        if (url == null) return OpenResult.Failure(Advice.RESCAN, null, "no data in intent")
        return try {
            OpenResult.Success(EvacqrDecoder.decode(DeepLink.extractPackageBytes(url, policy)))
        } catch (e: DeepLinkException) {
            OpenResult.Failure(Advice.RESCAN, null, e.message ?: "bad link")
        } catch (e: EvacqrException) {
            OpenResult.Failure(adviceFor(e.category), e.category, e.message ?: "")
        } catch (e: RuntimeException) {
            // Защитная сетка: непредвиденный сбой это отказ, а не показ непроверенных данных.
            OpenResult.Failure(Advice.RESCAN, null, "unexpected: ${e.javaClass.simpleName}")
        }
    }

    private fun adviceFor(c: ErrorCategory) = when (c) {
        ErrorCategory.VERSION, ErrorCategory.UNSUPPORTED -> Advice.UPDATE_APP
        ErrorCategory.INVALID, ErrorCategory.UNKNOWN_SECTION -> Advice.CONTACT_ADMIN
        else -> Advice.RESCAN
    }
}
