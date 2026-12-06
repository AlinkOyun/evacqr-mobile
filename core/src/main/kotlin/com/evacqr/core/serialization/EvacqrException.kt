package com.evacqr.core.serialization

/** Категории ошибок декодирования, см. spec/docs/ERROR_HANDLING.md. Порядок проверок определяет категорию. */
enum class ErrorCategory { MAGIC, VERSION, UNSUPPORTED, CRC, DECOMPRESS, UNKNOWN_SECTION, FORMAT, INVALID }

/** [message] предназначено только для журнала, пользователю не показывается. */
class EvacqrException(val category: ErrorCategory, message: String) : Exception(message)

internal fun fail(cat: ErrorCategory, msg: String): Nothing = throw EvacqrException(cat, msg)
