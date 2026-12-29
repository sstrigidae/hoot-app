package app.hibou.tracker.data.transfer

/** One line of CSV by RFC 4180: quotes only where the field needs them. */
fun csvLine(fields: List<String>): String = fields.joinToString(",", postfix = "\r\n") { field ->
    if (field.any { it in ",\"\r\n" }) "\"${field.replace("\"", "\"\"")}\"" else field
}
