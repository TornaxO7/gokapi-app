package dev.tornax.gokapi.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class ErrorMappingTest {

    private fun http(method: String, path: String, status: Int, code: Int?, msg: String) =
        ApiException.Http(method, path, status, code, msg)

    @Test
    fun `login 401 on version means invalid token`() {
        val e = ErrorMapping.forLogin(http("GET", "/api/info/version", 401, 2, "Unauthorized"))
        assertEquals("API-Token ungültig", e.title)
        assertEquals("GET /api/info/version → 401 Unauthorized", e.raw)
    }

    @Test
    fun `login 401 on files list means missing view permission`() {
        val e = ErrorMapping.forLogin(http("GET", "/api/files/list", 401, 2, "Unauthorized"))
        assertEquals("API-Token ohne Leserecht", e.title)
        assertTrue(e.detail.contains("„View“"))
    }

    @Test
    fun `login network error means server unreachable`() {
        val e = ErrorMapping.forLogin(ApiException.Network("GET", "/api/info/version", false, IOException("connection refused")))
        assertEquals("Server nicht erreichbar", e.title)
        assertEquals("GET /api/info/version → connection refused", e.raw)
    }

    @Test
    fun `401 after login names the missing permission per action`() {
        val expected = mapOf(
            Action.DELETE to "„Delete“",
            Action.EDIT to "„Edit“",
            Action.UPLOAD to "„Upload“",
            Action.DOWNLOAD to "„Download“",
        )
        for ((action, perm) in expected) {
            val e = ErrorMapping.forAction(action, http("X", "/api/x", 401, 2, "Unauthorized"))
            assertEquals(action.noPermissionTitle, e.title)
            assertTrue("$action: ${e.detail}", e.detail.contains("Recht $perm"))
            assertTrue(e.detail.contains("Falls der Key inzwischen gelöscht wurde"))
        }
    }

    @Test
    fun `401 with NoPermission code explains foreign file`() {
        val e = ErrorMapping.forAction(
            Action.DELETE,
            http("DELETE", "/api/files/delete", 401, 6, "No permission to delete this file"),
        )
        assertEquals("Löschen nicht erlaubt", e.title)
        assertTrue(e.detail.contains("anderen Nutzer"))
        assertEquals("DELETE /api/files/delete → 401 No permission to delete this file", e.raw)
    }

    @Test
    fun `404 explains file is gone`() {
        val e = ErrorMapping.forAction(Action.EDIT, http("PUT", "/api/files/modify", 404, 5, "Invalid file ID provided."))
        assertEquals("Datei existiert nicht mehr", e.title)
    }

    @Test
    fun `timeouts use action specific wording`() {
        val e = ErrorMapping.forAction(
            Action.EDIT,
            ApiException.Network("PUT", "/api/files/modify", true, SocketTimeoutException()),
        )
        assertEquals("Änderungen nicht gespeichert", e.title)
        assertEquals("PUT /api/files/modify → timeout after 30 s", e.raw)
        assertTrue(e.detail.startsWith("Der Server hat nicht rechtzeitig geantwortet."))
    }
}
