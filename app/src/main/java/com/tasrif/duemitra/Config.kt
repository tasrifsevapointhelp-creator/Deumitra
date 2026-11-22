package com.tasrif.duemitra

object Config {
    /**
     * Tasrif Seva Point website member server (same Google Apps Script Web App the website uses).
     * DueMitra logs in with the SAME mobile number + password as the website.
     * Only website Premium members can use the app.
     */
    const val AUTH_URL = "https://script.google.com/macros/s/AKfycbxJUlm6zDbFVMVqQz35_6qtkTtdOTrFPx43kXKz7aYW_I1eedNJUFhzmQ0LGc67MZpFcA/exec"

    /** Website — used for "Register / Buy Premium" buttons. */
    const val SITE_URL = "https://tasrifsevapoint.pages.dev"

    /** Re-check Premium with the server at most this often (when internet is on). */
    const val RECHECK_MS = 6L * 60 * 60 * 1000

    const val SUPPORT_EMAIL = "tasrifsevapoint.help@gmail.com"
    const val BRAND = "Tasrif Seva Point"
}
