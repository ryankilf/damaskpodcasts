package uk.co.kilfeder.damask.podcasts.core.feed

/**
 * Why a feed couldn't be read, for the UI to put into words (strings live in the app's
 * resources, never here). Never carries the URL: private feed addresses are secrets.
 */
enum class FeedProblem {
    /** 404 or 410: the show's address leads nowhere now. */
    GONE,

    /** 429: the show's server asked us to slow down. */
    BUSY,

    /** 5xx: the show's server is having problems. */
    SERVER_TROUBLE,

    /** 401 or 403: a private feed that needs a login, or whose subscription has lapsed. */
    NEEDS_LOGIN,

    /** Only offered over plain HTTP, which the platform refuses. */
    INSECURE_ONLY,

    /** The secure connection (TLS, certificates) failed. */
    SECURE_FAILED,

    /** The server took too long to answer. */
    TIMED_OUT,

    /** No connection could be made. */
    NO_CONNECTION,

    /** Redirected too many times. */
    TOO_MANY_REDIRECTS,

    /** It answered, but not with a podcast feed. */
    NOT_A_FEED,

    /** Any other error status. */
    OTHER,
}
