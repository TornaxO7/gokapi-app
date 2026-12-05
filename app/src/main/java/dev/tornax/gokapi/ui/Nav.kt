package dev.tornax.gokapi.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.tornax.gokapi.ui.detail.DetailScreen
import dev.tornax.gokapi.ui.edit.EditScreen
import dev.tornax.gokapi.ui.files.FilesScreen
import dev.tornax.gokapi.ui.login.LoginScreen
import dev.tornax.gokapi.ui.upload.UploadScreen
import kotlinx.serialization.Serializable

@Serializable object LoginRoute
@Serializable object FilesRoute
@Serializable data class DetailRoute(val id: String)
@Serializable data class EditRoute(val id: String)
@Serializable object UploadRoute

@Composable
fun GokapiNavHost(loggedIn: Boolean, nav: NavHostController = rememberNavController()) {
    val container = appContainer()
    val pendingShare by container.pendingShare.collectAsStateWithLifecycle()
    val repository by container.repository.collectAsStateWithLifecycle()

    // „Teilen → Gokapi“: open the upload screen as soon as we are logged in.
    LaunchedEffect(pendingShare, repository) {
        if (pendingShare != null && repository != null) {
            val onUpload = nav.currentDestination?.route?.endsWith("UploadRoute") == true
            if (!onUpload) nav.navigate(UploadRoute) { launchSingleTop = true }
        }
    }

    NavHost(
        navController = nav,
        startDestination = if (loggedIn) FilesRoute else LoginRoute,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
    ) {
        composable<LoginRoute> {
            LoginScreen(onLoggedIn = {
                nav.navigate(FilesRoute) { popUpTo<LoginRoute> { inclusive = true } }
            })
        }
        composable<FilesRoute> {
            FilesScreen(
                onOpenFile = { nav.navigate(DetailRoute(it)) },
                onUpload = { nav.navigate(UploadRoute) { launchSingleTop = true } },
                onLoggedOut = {
                    nav.navigate(LoginRoute) { popUpTo<FilesRoute> { inclusive = true } }
                },
            )
        }
        composable<DetailRoute> { entry ->
            val id = entry.toRoute<DetailRoute>().id
            DetailScreen(
                fileId = id,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(EditRoute(it)) },
            )
        }
        composable<EditRoute> { entry ->
            EditScreen(fileId = entry.toRoute<EditRoute>().id, onClose = { nav.popBackStack() })
        }
        composable<UploadRoute> {
            UploadScreen(
                onClose = { nav.popBackStack() },
                onUploaded = { nav.popBackStack() },
            )
        }
    }
}
