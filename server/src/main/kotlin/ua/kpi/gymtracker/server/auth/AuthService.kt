package ua.kpi.gymtracker.server.auth

import io.ktor.http.HttpStatusCode
import org.mindrot.jbcrypt.BCrypt
import ua.kpi.gymtracker.server.ApiException
import ua.kpi.gymtracker.server.data.UserRepository
import ua.kpi.gymtracker.shared.AuthRequest
import ua.kpi.gymtracker.shared.AuthResponse

class AuthService(private val users: UserRepository, private val tokens: TokenService) {

    suspend fun register(request: AuthRequest): AuthResponse {
        val email = request.email.trim().lowercase()
        if (!EMAIL.matches(email)) throw ApiException(HttpStatusCode.BadRequest, "Некоректна адреса пошти")
        if (request.password.length < 8) throw ApiException(HttpStatusCode.BadRequest, "Пароль має містити щонайменше 8 символів")
        if (request.password.toByteArray().size > 72) throw ApiException(HttpStatusCode.BadRequest, "Пароль занадто довгий")
        val userId = users.create(email, BCrypt.hashpw(request.password, BCrypt.gensalt()))
            ?: throw ApiException(HttpStatusCode.Conflict, "Користувач з такою поштою вже існує")
        return AuthResponse(tokens.create(userId), email)
    }

    suspend fun login(request: AuthRequest): AuthResponse {
        val email = request.email.trim().lowercase()
        val user = users.findByEmail(email)
        if (user == null || !BCrypt.checkpw(request.password, user.passwordHash)) {
            throw ApiException(HttpStatusCode.Unauthorized, "Неправильна пошта або пароль")
        }
        return AuthResponse(tokens.create(user.id), email)
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
