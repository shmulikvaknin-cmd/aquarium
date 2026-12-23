package com.expensetracker.app.planner.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.app.bridge.Shekels
import com.expensetracker.app.planner.image.ImageDraft
import com.expensetracker.app.planner.image.ImageOcr
import com.expensetracker.app.planner.image.ImageSaveAs
import com.expensetracker.app.planner.image.ImageSaveRequest
import com.expensetracker.app.planner.image.ImageTextParser
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val DATE_INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")
private val TIME_INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

/**
 * "הוסף מתמונה": pick a screenshot or take a photo, read it on the phone, then confirm every
 * field before saving. A field that was not read stays empty and is marked "חסר מידע".
 * Nothing is saved until the user presses "שמירה", and the image is not uploaded anywhere.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImageIntakeDialog(onDismiss: () -> Unit, onSave: (ImageSaveRequest) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf<ImageDraft?>(null) }

    var title by remember { mutableStateOf("") }
    var date by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var place by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var saveAs by remember { mutableStateOf(ImageSaveAs.EVENT) }

    fun applyDraft(read: ImageDraft) {
        draft = read
        title = read.title
        date = read.date?.format(DATE_INPUT) ?: ""
        time = read.time?.format(TIME_INPUT) ?: ""
        place = read.place
        amount = read.amountAgorot?.let { Shekels.toInputText(it) } ?: ""
        saveAs = when {
            read.amountAgorot != null && read.date == null -> ImageSaveAs.EXPENSE
            read.date != null -> ImageSaveAs.EVENT
            else -> ImageSaveAs.TASK
        }
    }

    fun read(uri: Uri) {
        busy = true
        error = null
        scope.launch {
            runCatching { ImageOcr.readText(context, uri) }
                .onSuccess { text -> applyDraft(ImageTextParser.parse(text, LocalDate.now(zone))) }
                .onFailure { error = "לא הצלחתי לקרוא את התמונה. אפשר לנסות תמונה אחרת, או למלא את הפרטים ידנית." }
            busy = false
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) read(uri)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap: Bitmap? ->
        if (bitmap != null) {
            scope.launch {
                val uri = withContext(Dispatchers.IO) {
                    val file = File(context.cacheDir, "image-intake.jpg")
                    FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    Uri.fromFile(file)
                }
                read(uri)
            }
        }
    }

    val parsedDate = date.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { LocalDate.parse(it, DATE_INPUT) }.getOrNull()
    }
    val dateValid = date.isBlank() || parsedDate != null
    val parsedTime = time.trim().takeIf { it.isNotEmpty() }?.let {
        runCatching { LocalTime.parse(it, TIME_INPUT) }.getOrNull()
    }
    val timeValid = time.isBlank() || parsedTime != null
    val amountAgorot = if (amount.isBlank()) null else Shekels.parseAgorot(amount)
    val amountValid = amount.isBlank() || amountAgorot != null
    val canSave = title.isNotBlank() && dateValid && timeValid && amountValid &&
        (saveAs != ImageSaveAs.EXPENSE || amountAgorot != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("הוסף מתמונה") },
        text = {
            Column(
                Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "בחר צילום מסך של תור, חשבונית או הודעה. הקריאה נעשית בטלפון בלבד, " +
                        "והתמונה לא נשלחת לשום מקום. לפני שמירה תראה את כל הפרטים ותוכל לתקן.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !busy,
                        onClick = {
                            gallery.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    ) { Text("בחירת תמונה") }
                    OutlinedButton(enabled = !busy, onClick = { camera.launch(null) }) { Text("צילום") }
                }
                if (busy) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text("קורא את התמונה…")
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (draft != null || error != null) {
                    MissingField(title.isBlank())
                    OutlinedTextField(title, { title = it }, label = { Text("כותרת") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    MissingField(date.isBlank())
                    OutlinedTextField(
                        date, { date = it }, label = { Text("תאריך") }, placeholder = { Text("27.12.2026") },
                        singleLine = true, isError = !dateValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MissingField(time.isBlank())
                    OutlinedTextField(
                        time, { time = it }, label = { Text("שעה") }, placeholder = { Text("16:50") },
                        singleLine = true, isError = !timeValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MissingField(place.isBlank())
                    OutlinedTextField(place, { place = it }, label = { Text("מקום") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    MissingField(amount.isBlank())
                    OutlinedTextField(
                        amount, { amount = it }, label = { Text("סכום בשקלים") },
                        singleLine = true, isError = !amountValid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("לשמור כ:", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ImageSaveAs.entries.forEach { kind ->
                            FilterChip(selected = saveAs == kind, onClick = { saveAs = kind }, label = { Text(kind.label) })
                        }
                    }
                    if (saveAs == ImageSaveAs.EXPENSE && amountAgorot == null) {
                        Text("להוצאה צריך סכום.", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave && draft != null,
                onClick = {
                    val dueAt = parsedDate?.atTime(parsedTime ?: LocalTime.of(9, 0))
                        ?.atZone(zone)?.toInstant()?.toEpochMilli()
                    onSave(
                        ImageSaveRequest(
                            title = title.trim(), dueAt = dueAt, date = parsedDate,
                            place = place.trim(), amountAgorot = amountAgorot, saveAs = saveAs,
                        )
                    )
                },
            ) { Text("שמירה") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

@Composable
private fun MissingField(missing: Boolean) {
    if (missing) {
        Text(
            "חסר מידע: לא זוהה מהתמונה, אפשר למלא ידנית.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
