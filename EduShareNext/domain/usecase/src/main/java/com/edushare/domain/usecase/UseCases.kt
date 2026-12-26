package com.edushare.domain.usecase

import com.edushare.domain.model.User
import com.edushare.domain.repository.AuthRepository
import com.edushare.domain.repository.CourseRepository

/** UseCase：封装单一业务动作，供 ViewModel 调用。 */

class LoginUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(username: String, password: String): Result<User> =
        auth.login(username, password)
}

class LogoutUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(invalidateServer: Boolean = true) = auth.logout(invalidateServer)
}

class RegisterUseCase(private val auth: AuthRepository) {
    suspend operator fun invoke(username: String, password: String, nickname: String? = null) =
        auth.register(username, password, nickname)
}

class RefreshCoursesUseCase(private val courses: CourseRepository) {
    suspend operator fun invoke() = courses.refreshCourses()
}
