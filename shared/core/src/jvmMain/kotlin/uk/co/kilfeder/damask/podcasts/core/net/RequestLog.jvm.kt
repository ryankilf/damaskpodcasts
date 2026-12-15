package uk.co.kilfeder.damask.podcasts.core.net

internal actual fun writeHttpLog(line: String) {
    System.err.println("[http] $line")
}
