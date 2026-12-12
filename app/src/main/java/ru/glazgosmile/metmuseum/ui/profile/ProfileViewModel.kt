package ru.glazgosmile.metmuseum.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.glazgosmile.metmuseum.domain.model.UserProfile
import ru.glazgosmile.metmuseum.domain.repository.ProfileRepository
import ru.glazgosmile.metmuseum.utils.NotificationScheduler
import ru.glazgosmile.metmuseum.utils.isValidTime
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: ProfileRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val profile: StateFlow<UserProfile?> = repository.profileFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun updateProfile(
        fullName: String,
        position: String,
        resumeUrl: String,
        avatarBytes: ByteArray?,
        favoriteTime: String,
        onSuccess: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!isValidTime(favoriteTime)) {
            onError("Введите время в формате HH:mm")
            return
        }
        viewModelScope.launch {
            val exactAlarm = try {
                withContext(Dispatchers.IO) {
                    val currentProfile = repository.profileFlow.first()
                    val avatarPath = avatarBytes?.let { repository.saveAvatar(it) }
                        ?: currentProfile.avatarPath
                    repository.updateProfile(
                        currentProfile.copy(
                            fullName = fullName,
                            position = position,
                            resumeUrl = resumeUrl,
                            avatarPath = avatarPath,
                            favoriteTime = favoriteTime
                        )
                    )
                    NotificationScheduler.schedule(context, favoriteTime, fullName)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError("Не удалось сохранить профиль или напоминание: ${e.message.orEmpty()}")
                return@launch
            }
            onSuccess(exactAlarm)
        }
    }
}
