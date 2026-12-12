package ru.glazgosmile.metmuseum.ui.profile

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import java.io.ByteArrayOutputStream
import java.util.Locale
import ru.glazgosmile.metmuseum.utils.NotificationScheduler
import ru.glazgosmile.metmuseum.utils.isValidTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    onBack: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var fullName by rememberSaveable { mutableStateOf("") }
    var position by rememberSaveable { mutableStateOf("") }
    var resumeUrl by rememberSaveable { mutableStateOf("") }
    var newAvatarBytes by remember { mutableStateOf<ByteArray?>(null) }
    var previewAvatar by remember { mutableStateOf<Any?>(null) }

    var favoriteTime by rememberSaveable { mutableStateOf("") }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    val validTime = isValidTime(favoriteTime)

    LaunchedEffect(profile) {
        val saved = profile ?: return@LaunchedEffect
        if (!initialized) {
            fullName = saved.fullName
            position = saved.position
            resumeUrl = saved.resumeUrl
            favoriteTime = saved.favoriteTime
            initialized = true
        }
        if (previewAvatar == null) previewAvatar = saved.avatarPath
    }

    var showImageSourceDialog by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            newAvatarBytes = context.contentResolver.openInputStream(it)?.use { stream ->
                stream.readBytes()
            }
            previewAvatar = it
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        bitmap?.let {
            val stream = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.JPEG, 100, stream)
            newAvatarBytes = stream.toByteArray()
            previewAvatar = it
        }
    }

    val galleryPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        galleryLauncher.launch("image/*")
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            cameraLauncher.launch(null)
        } else {
            android.widget.Toast.makeText(
                context,
                "Без разрешения на камеру съемка невозможна",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun saveProfile() {
        viewModel.updateProfile(
            fullName, position, resumeUrl, newAvatarBytes, favoriteTime,
            onSuccess = { exactAlarm ->
                isSaving = false
                val message = when {
                    !NotificationManagerCompat.from(context).areNotificationsEnabled() ->
                        "Профиль сохранён. Разрешите уведомления в настройках приложения."
                    exactAlarm -> "Напоминание установлено на $favoriteTime"
                    else -> "Напоминание установлено, но без разрешения возможна задержка."
                }
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                onBack()
            },
            onError = { message ->
                isSaving = false
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            }
        )
    }

    val exactAlarmLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isSaving = true
        saveProfile()
    }

    fun requestExactAlarmOrSave() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            !NotificationScheduler.canScheduleExactly(context)
        ) {
            try {
                Toast.makeText(context, "Разрешите точные напоминания, чтобы получить уведомление вовремя.", Toast.LENGTH_LONG).show()
                exactAlarmLauncher.launch(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                )
                return
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        saveProfile()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        isSaving = true
        requestExactAlarmOrSave()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Редактирование") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                actions = {
                    IconButton(
                        enabled = initialized && profile != null && validTime && !isSaving,
                        onClick = {
                            isSaving = true
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                                PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                requestExactAlarmOrSave()
                            }
                        }
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Сохранить")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape)
                    .clickable(enabled = initialized && !isSaving) { showImageSourceDialog = true },
                contentAlignment = Alignment.Center
            ) {
                if (previewAvatar != null) {
                    AsyncImage(model = previewAvatar, contentDescription = "Аватар", modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(64.dp))
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("ФИО") },
                enabled = initialized && !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = position,
                onValueChange = { position = it },
                label = { Text("Должность") },
                enabled = initialized && !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = resumeUrl,
                onValueChange = { resumeUrl = it },
                label = { Text("Ссылка на резюме (PDF)") },
                enabled = initialized && !isSaving,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = favoriteTime,
                onValueChange = { favoriteTime = it },
                label = { Text("Время любимой пары") },
                placeholder = { Text("HH:mm") },
                singleLine = true,
                enabled = initialized && !isSaving,
                isError = favoriteTime.isNotEmpty() && !validTime,
                supportingText = {
                    Text(
                        if (favoriteTime.isNotEmpty() && !validTime)
                            "Введите время от 00:00 до 23:59 в формате HH:mm"
                        else "Обязательное поле (HH:mm)"
                    )
                },
                trailingIcon = {
                    IconButton(onClick = { showTimePicker = true }, enabled = initialized && !isSaving) {
                        Icon(Icons.Default.DateRange, contentDescription = "Выбрать время")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = if (validTime) favoriteTime.substringBefore(":").toInt() else 12,
            initialMinute = if (validTime) favoriteTime.substringAfter(":").toInt() else 0,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Время любимой пары") },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    favoriteTime = String.format(Locale.ROOT, "%02d:%02d", pickerState.hour, pickerState.minute)
                    showTimePicker = false
                }) { Text("Выбрать") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Отмена") }
            }
        )
    }

    if (showImageSourceDialog) {
        AlertDialog(
            onDismissRequest = { showImageSourceDialog = false },
            title = { Text("Выберите фото") },
            text = { Text("Откуда взять аватарку?") },
            confirmButton = {
                TextButton(onClick = {
                    showImageSourceDialog = false

                    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        Manifest.permission.READ_MEDIA_IMAGES
                    } else {
                        Manifest.permission.READ_EXTERNAL_STORAGE
                    }

                    val hasPermission = androidx.core.content.ContextCompat.checkSelfPermission(
                        context, permission
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED

                    if (hasPermission) {
                        galleryLauncher.launch("image/*")
                    } else {
                        galleryPermissionLauncher.launch(permission)
                    }
                }) { Text("Галерея") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImageSourceDialog = false
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }) { Text("Камера") }
            }
        )
    }
}
