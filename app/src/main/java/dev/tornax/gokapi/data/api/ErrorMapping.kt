package dev.tornax.gokapi.data.api

import dev.tornax.gokapi.data.api.dto.GokapiErrorCode

/** Content of the red error card (title, explanation, raw request line). */
data class UiError(
    val title: String,
    val detail: String,
    val raw: String,
) {
    /** Text put on the clipboard by „Copy to clipboard“. */
    fun asClipboardText(): String = "$title\n$detail\n$raw"
}

/** What the user was trying to do – decides wording and the API permission needed. */
enum class Action(
    /** Name of the API-key permission as shown in Gokapi's „API“ menu. */
    val permission: String,
    /** Verb used in „Keine Berechtigung zum …“. */
    val noPermissionTitle: String,
    /** Title for network failures. */
    val networkTitle: String,
    /** Sentence appended to network failures (what state things are in now). */
    val networkHint: String,
) {
    LIST(
        permission = "View",
        noPermissionTitle = "Keine Berechtigung zum Anzeigen",
        networkTitle = "Dateien konnten nicht geladen werden",
        networkHint = "Ziehe die Liste nach unten, um es erneut zu versuchen.",
    ),
    DOWNLOAD(
        permission = "Download",
        noPermissionTitle = "Keine Berechtigung zum Herunterladen",
        networkTitle = "Download fehlgeschlagen",
        networkHint = "Versuche es erneut, sobald die Verbindung wieder steht.",
    ),
    EDIT(
        permission = "Edit",
        noPermissionTitle = "Keine Berechtigung zum Bearbeiten",
        networkTitle = "Änderungen nicht gespeichert",
        networkHint = "Tippe erneut auf „Save“. Deine Eingaben bleiben erhalten.",
    ),
    DELETE(
        permission = "Delete",
        noPermissionTitle = "Löschen nicht erlaubt",
        networkTitle = "Löschen fehlgeschlagen",
        networkHint = "Ob die Datei gelöscht wurde, ist unklar. Lade die Liste neu, bevor du es erneut versuchst.",
    ),
    UPLOAD(
        permission = "Upload",
        noPermissionTitle = "Keine Upload-Berechtigung",
        networkTitle = "Upload abgebrochen",
        networkHint = "Bereits hochgeladene Teile werden verworfen. Versuche es erneut.",
    ),
}

object ErrorMapping {

    private const val CONNECTION_HINT =
        "Prüfe deine Internet- bzw. VPN-Verbindung."

    /**
     * Errors while logging in. Here a 401 on `/info/version` means the key itself is invalid
     * (that endpoint needs no permission), a 401 on `/files/list` means the key lacks „View“.
     */
    fun forLogin(e: Throwable): UiError = when (e) {
        is ApiException.Network -> UiError(
            title = "Server nicht erreichbar",
            detail = "Unter dieser URL antwortet kein Gokapi-Server. Prüfe, ob die Adresse mit https:// " +
                "beginnt, richtig geschrieben ist und der Server von diesem Gerät aus erreichbar ist " +
                "(z. B. nur über VPN).",
            raw = e.raw,
        )

        is ApiException.InvalidResponse -> notGokapi(e)

        is ApiException.Http -> when {
            e.status == 429 -> rateLimited(e)
            e.status == 401 && e.path.endsWith("/files/list") -> UiError(
                title = "API-Token ohne Leserecht",
                detail = "Der Token ist gültig, darf aber keine Dateien anzeigen. Gib dem Key in Gokapi " +
                    "unter „API“ das Recht „View“ – ohne dieses Recht kann die App keine Dateiliste laden.",
                raw = e.raw,
            )
            e.status == 401 -> UiError(
                title = "API-Token ungültig",
                detail = "Der Server hat die Anfrage abgelehnt. Der Token ist falsch, wurde gelöscht oder " +
                    "gehört zu einem anderen Server. Lege in Gokapi unter „API“ einen neuen Key an und " +
                    "füge ihn hier ein.",
                raw = e.raw,
            )
            e.status == 404 -> notGokapi(e)
            else -> generic(e)
        }

        else -> unexpected(e)
    }

    /** Errors after a successful login. A 401 is reported as missing permission. */
    fun forAction(action: Action, e: Throwable): UiError = when (e) {
        is ApiException.Network -> UiError(
            title = action.networkTitle,
            detail = (if (e.isTimeout) "Der Server hat nicht rechtzeitig geantwortet. " else "Der Server ist nicht erreichbar. ") +
                "$CONNECTION_HINT ${action.networkHint}",
            raw = e.raw,
        )

        is ApiException.InvalidResponse -> notGokapi(e)

        is ApiException.Http -> when {
            e.status == 401 -> missingPermission(action, e)
            e.status == 404 -> UiError(
                title = "Datei existiert nicht mehr",
                detail = "Der Server kennt diese Datei-ID nicht. Sie wurde vermutlich bereits gelöscht – " +
                    "von dir auf einem anderen Gerät oder automatisch, weil das Download-Limit oder das " +
                    "Ablaufdatum erreicht war. Gehe zurück und aktualisiere die Liste.",
                raw = e.raw,
            )
            e.status == 429 -> rateLimited(e)
            e.errorCode == GokapiErrorCode.FILE_TOO_LARGE -> UiError(
                title = "Datei zu groß",
                detail = "Der Server hat die Datei wegen ihrer Größe abgelehnt. Wähle eine kleinere Datei " +
                    "oder erhöhe das Limit (MaxFileSizeMB) in der Gokapi-Konfiguration.",
                raw = e.raw,
            )
            else -> generic(e)
        }

        else -> unexpected(e)
    }

    /**
     * 401 after login. Gokapi distinguishes two cases via `ErrorCode`:
     * - `InvalidApiKey` (2): the key lacks the API permission for this endpoint (or was deleted)
     * - `NoPermission` (6): the key may call the endpoint, but the file belongs to another user
     */
    fun missingPermission(action: Action, e: ApiException.Http): UiError {
        val detail = when (e.errorCode) {
            GokapiErrorCode.NO_PERMISSION ->
                "Der Server hat die Anfrage abgelehnt, weil die Datei einem anderen Nutzer gehört und " +
                    "dein Gokapi-Benutzer keine Rechte für fremde Dateien hat. Ein Admin kann dir diese " +
                    "Rechte in Gokapi unter „Users“ geben."

            GokapiErrorCode.ADMIN_ONLY ->
                "Diese Aktion ist nur für Admins erlaubt. Melde dich mit dem API-Key eines Admin-Benutzers an."

            else ->
                "Der Server hat die Anfrage abgelehnt. Wahrscheinlich fehlt deinem API-Token das Recht " +
                    "„${action.permission}“. Gib dem Key in Gokapi unter „API“ dieses Recht. " +
                    "Falls der Key inzwischen gelöscht wurde, melde dich neu an."
        }
        return UiError(title = action.noPermissionTitle, detail = detail, raw = e.raw)
    }

    private fun rateLimited(e: ApiException) = UiError(
        title = "Zu viele Anfragen",
        detail = "Der Server blockiert vorübergehend weitere Anfragen von diesem Gerät, meist nach " +
            "mehreren falschen API-Tokens. Warte ein paar Minuten und versuche es dann erneut.",
        raw = e.raw,
    )

    private fun notGokapi(e: ApiException) = UiError(
        title = "Kein Gokapi-Server",
        detail = "Unter dieser URL antwortet zwar ein Server, aber nicht die Gokapi-API. Prüfe die " +
            "Adresse – gemeint ist die Basis-URL deiner Gokapi-Instanz, z. B. https://share.example.com. " +
            "Gokapi 1.x wird nicht unterstützt.",
        raw = e.raw,
    )

    private fun generic(e: ApiException.Http) = UiError(
        title = "Server-Fehler (${e.status})",
        detail = "Der Server hat die Anfrage nicht ausgeführt: „${e.serverMessage}“.",
        raw = e.raw,
    )

    private fun unexpected(e: Throwable) = UiError(
        title = "Unerwarteter Fehler",
        detail = "Etwas ist schiefgelaufen. Kopiere die Fehlermeldung, wenn du das Problem melden möchtest.",
        raw = "${e::class.java.simpleName}: ${e.message}",
    )
}
