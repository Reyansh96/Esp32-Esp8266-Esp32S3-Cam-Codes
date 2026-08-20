package com.studywithai.app.ui.nav

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.studywithai.app.AppContainer
import com.studywithai.app.ui.chapter.ChapterScreen
import com.studywithai.app.ui.library.LibraryScreen
import com.studywithai.app.ui.quiz.QuizScreen
import com.studywithai.app.ui.quiz.ResultScreen
import com.studywithai.app.ui.settings.SettingsScreen

object Routes {
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val CHAPTER = "chapter/{chapterId}"
    const val QUIZ = "quiz/{chapterId}/{quizId}"
    const val RESULT = "result/{chapterId}/{attemptId}"

    fun chapter(id: String) = "chapter/$id"
    fun quiz(chapterId: String, quizId: String) = "quiz/$chapterId/$quizId"
    fun result(chapterId: String, attemptId: String) = "result/$chapterId/$attemptId"
}

@Composable
fun StudyNavHost(
    container: AppContainer,
    incomingPdf: Uri?,
    onIncomingPdfHandled: () -> Unit,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Routes.LIBRARY,
        enterTransition = { slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(220)) },
        exitTransition = { fadeOut(tween(160)) },
        popEnterTransition = { fadeIn(tween(200)) },
        popExitTransition = { slideOutHorizontally(tween(240)) { it / 6 } + fadeOut(tween(200)) }
    ) {
        composable(Routes.LIBRARY) {
            LibraryScreen(
                container = container,
                incomingPdf = incomingPdf,
                onIncomingPdfHandled = onIncomingPdfHandled,
                onOpenChapter = { navController.navigate(Routes.chapter(it)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.CHAPTER,
            arguments = listOf(navArgument("chapterId") { type = NavType.StringType })
        ) { entry ->
            val chapterId = entry.arguments?.getString("chapterId").orEmpty()
            ChapterScreen(
                container = container,
                chapterId = chapterId,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onStartQuiz = { quizId -> navController.navigate(Routes.quiz(chapterId, quizId)) },
                onOpenResult = { attemptId -> navController.navigate(Routes.result(chapterId, attemptId)) }
            )
        }

        composable(
            route = Routes.QUIZ,
            arguments = listOf(
                navArgument("chapterId") { type = NavType.StringType },
                navArgument("quizId") { type = NavType.StringType }
            )
        ) { entry ->
            val chapterId = entry.arguments?.getString("chapterId").orEmpty()
            val quizId = entry.arguments?.getString("quizId").orEmpty()
            QuizScreen(
                container = container,
                chapterId = chapterId,
                quizId = quizId,
                onExit = { navController.popBackStack() },
                onSubmitted = { attemptId ->
                    // The test itself is finished — replace it so Back goes to the chapter.
                    navController.navigate(Routes.result(chapterId, attemptId)) {
                        popUpTo(Routes.QUIZ) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.RESULT,
            arguments = listOf(
                navArgument("chapterId") { type = NavType.StringType },
                navArgument("attemptId") { type = NavType.StringType }
            )
        ) { entry ->
            val chapterId = entry.arguments?.getString("chapterId").orEmpty()
            val attemptId = entry.arguments?.getString("attemptId").orEmpty()
            ResultScreen(
                container = container,
                chapterId = chapterId,
                attemptId = attemptId,
                onDone = {
                    navController.popBackStack(Routes.chapter(chapterId), inclusive = false)
                }
            )
        }
    }

    // A PDF arrived via "Open with" while a chapter was open — get back to the library,
    // which is the screen that knows how to import it.
    LaunchedEffect(incomingPdf) {
        if (incomingPdf != null) {
            navController.popBackStack(Routes.LIBRARY, inclusive = false)
        }
    }
}
