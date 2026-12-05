package dev.tornax.gokapi.data.api

import dev.tornax.gokapi.R
import dev.tornax.gokapi.text.UiText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class ErrorMappingTest {

    private fun http(method: String, path: String, status: Int, code: Int?, msg: String) =
        ApiException.Http(method, path, status, code, msg)

    @Test
    fun `login 401 on version means invalid token`() {
        val e = ErrorMapping.forLogin(http("GET", "/api/info/version", 401, 2, "Unauthorized"))
        assertEquals(UiText.res(R.string.err_invalid_token_title), e.title)
        assertEquals("GET /api/info/version → 401 Unauthorized", e.raw)
    }

    @Test
    fun `login 401 on files list means missing view permission`() {
        val e = ErrorMapping.forLogin(http("GET", "/api/files/list", 401, 2, "Unauthorized"))
        assertEquals(UiText.res(R.string.err_no_view_title), e.title)
        assertEquals(UiText.res(R.string.err_no_view_detail), e.detail)
    }

    @Test
    fun `login network error means server unreachable`() {
        val e = ErrorMapping.forLogin(ApiException.Network("GET", "/api/info/version", false, IOException("connection refused")))
        assertEquals(UiText.res(R.string.err_unreachable_title), e.title)
        assertEquals("GET /api/info/version → connection refused", e.raw)
    }

    @Test
    fun `401 after login names the missing permission per action`() {
        val expected = mapOf(
            Action.DELETE to "Delete",
            Action.EDIT to "Edit",
            Action.UPLOAD to "Upload",
            Action.DOWNLOAD to "Download",
            Action.LIST to "View",
        )
        for ((action, perm) in expected) {
            val e = ErrorMapping.forAction(action, http("X", "/api/x", 401, 2, "Unauthorized"))
            assertEquals(UiText.res(action.noPermissionTitle), e.title)
            assertEquals(UiText.res(R.string.err_permission_detail, perm), e.detail)
        }
    }

    @Test
    fun `401 with NoPermission code explains foreign file`() {
        val e = ErrorMapping.forAction(
            Action.DELETE,
            http("DELETE", "/api/files/delete", 401, 6, "No permission to delete this file"),
        )
        assertEquals(UiText.res(R.string.act_delete_no_perm), e.title)
        assertEquals(UiText.res(R.string.err_foreign_file_detail), e.detail)
        assertEquals("DELETE /api/files/delete → 401 No permission to delete this file", e.raw)
    }

    @Test
    fun `404 explains file is gone`() {
        val e = ErrorMapping.forAction(Action.EDIT, http("PUT", "/api/files/modify", 404, 5, "Invalid file ID provided."))
        assertEquals(UiText.res(R.string.err_file_gone_title), e.title)
    }

    @Test
    fun `timeouts use action specific wording`() {
        val e = ErrorMapping.forAction(
            Action.EDIT,
            ApiException.Network("PUT", "/api/files/modify", true, SocketTimeoutException()),
        )
        assertEquals(UiText.res(R.string.act_edit_net), e.title)
        assertEquals("PUT /api/files/modify → timeout after 30 s", e.raw)
        assertEquals(
            UiText.join(
                UiText.res(R.string.err_net_timeout),
                UiText.res(R.string.err_net_check_connection),
                UiText.res(R.string.act_edit_hint),
            ),
            e.detail,
        )
    }
}
