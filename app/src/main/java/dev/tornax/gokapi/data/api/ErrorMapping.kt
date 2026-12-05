package dev.tornax.gokapi.data.api

import androidx.annotation.StringRes
import dev.tornax.gokapi.R
import dev.tornax.gokapi.data.api.dto.GokapiErrorCode
import dev.tornax.gokapi.text.UiText

/** Content of the red error card. [raw] is the technical request line and is never translated. */
data class UiError(
    val title: UiText,
    val detail: UiText,
    val raw: String,
) {
    constructor(@StringRes title: Int, @StringRes detail: Int, raw: String) :
        this(UiText.res(title), UiText.res(detail), raw)
}

/** What the user was trying to do – decides wording and the API permission needed. */
enum class Action(
    /** Name of the API-key permission exactly as shown in Gokapi's „API“ menu (not translated). */
    val permission: String,
    @StringRes val noPermissionTitle: Int,
    @StringRes val networkTitle: Int,
    @StringRes val networkHint: Int,
) {
    LIST("View", R.string.act_list_no_perm, R.string.act_list_net, R.string.act_list_hint),
    DOWNLOAD("Download", R.string.act_download_no_perm, R.string.act_download_net, R.string.act_download_hint),
    EDIT("Edit", R.string.act_edit_no_perm, R.string.act_edit_net, R.string.act_edit_hint),
    DELETE("Delete", R.string.act_delete_no_perm, R.string.act_delete_net, R.string.act_delete_hint),
    UPLOAD("Upload", R.string.act_upload_no_perm, R.string.act_upload_net, R.string.act_upload_hint),
}

object ErrorMapping {

    /**
     * Errors while logging in. A 401 on `/info/version` means the key itself is invalid
     * (that endpoint needs no permission), a 401 on `/files/list` means the key lacks „View“.
     */
    fun forLogin(e: Throwable): UiError = when (e) {
        is ApiException.Network -> UiError(R.string.err_unreachable_title, R.string.err_unreachable_detail, e.raw)
        is ApiException.InvalidResponse -> notGokapi(e)
        is ApiException.Http -> when {
            e.status == 429 -> rateLimited(e)
            e.status == 401 && e.path.endsWith("/files/list") ->
                UiError(R.string.err_no_view_title, R.string.err_no_view_detail, e.raw)
            e.status == 401 -> UiError(R.string.err_invalid_token_title, R.string.err_invalid_token_detail, e.raw)
            e.status == 404 -> notGokapi(e)
            else -> generic(e)
        }
        else -> unexpected(e)
    }

    /** Errors after a successful login. A 401 is reported as missing permission. */
    fun forAction(action: Action, e: Throwable): UiError = when (e) {
        is ApiException.Network -> UiError(
            title = UiText.res(action.networkTitle),
            detail = UiText.join(
                UiText.res(if (e.isTimeout) R.string.err_net_timeout else R.string.err_net_unreachable),
                UiText.res(R.string.err_net_check_connection),
                UiText.res(action.networkHint),
            ),
            raw = e.raw,
        )
        is ApiException.InvalidResponse -> notGokapi(e)
        is ApiException.Http -> when {
            e.status == 401 -> missingPermission(action, e)
            e.status == 404 -> UiError(R.string.err_file_gone_title, R.string.err_file_gone_detail, e.raw)
            e.status == 429 -> rateLimited(e)
            e.errorCode == GokapiErrorCode.FILE_TOO_LARGE ->
                UiError(R.string.err_too_large_server_title, R.string.err_too_large_server_detail, e.raw)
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
            GokapiErrorCode.NO_PERMISSION -> UiText.res(R.string.err_foreign_file_detail)
            GokapiErrorCode.ADMIN_ONLY -> UiText.res(R.string.err_admin_only_detail)
            else -> UiText.res(R.string.err_permission_detail, action.permission)
        }
        return UiError(UiText.res(action.noPermissionTitle), detail, e.raw)
    }

    private fun rateLimited(e: ApiException) =
        UiError(R.string.err_rate_limited_title, R.string.err_rate_limited_detail, e.raw)

    private fun notGokapi(e: ApiException) =
        UiError(R.string.err_not_gokapi_title, R.string.err_not_gokapi_detail, e.raw)

    private fun generic(e: ApiException.Http) = UiError(
        UiText.res(R.string.err_server_title, e.status),
        UiText.res(R.string.err_server_detail, e.serverMessage),
        e.raw,
    )

    private fun unexpected(e: Throwable) = UiError(
        R.string.err_unexpected_title,
        R.string.err_unexpected_detail,
        "${e::class.java.simpleName}: ${e.message}",
    )
}
