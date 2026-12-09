package com.whatsavail

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.whatsavail.data.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import java.util.UUID

@Composable
internal fun SecurityPage(assessmentDao: AssessmentRecordDao) {
    val records by assessmentDao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var officer by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("") }
    var authorization by remember { mutableStateOf("") }
    var deviceName by remember { mutableStateOf("") }
    var deviceIdentifier by remember { mutableStateOf("") }
    var radioType by remember { mutableStateOf("Bluetooth LE") }
    var notes by remember { mutableStateOf("") }
    var serviceUuids by remember { mutableStateOf("") }
    var modeIndex by remember { mutableIntStateOf(0) }
    var findingIndex by remember { mutableIntStateOf(0) }
    var sessionStartedAt by remember { mutableStateOf<Long?>(null) }
    var sessionId by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("No active screening session.") }
    var exportText by remember { mutableStateOf<String?>(null) }

    val modes = AssessmentMode.entries
    val findings = AssessmentFinding.entries
    val active = sessionStartedAt != null

    SecurityPageColumn {
        SecurityPageHeading("Security", "Officer-led screening and locally retained assessment evidence.")
        SecuritySecurityInfoCard("Operational boundary", "This screen records officer-entered observations and test outcomes. It does not initiate Bluetooth connections, pairing, authentication, service reads, audio playback, or device control. Recorded findings are not automatic legal conclusions.")

        if (!active) {
            SecurityInfoCard("No active session", "Confirm the venue's screening authorization and applicable waiver before beginning.")
            Button(onClick = {
                sessionStartedAt = System.currentTimeMillis()
                sessionId = UUID.randomUUID().toString()
                status = "Session started. Record findings as they are observed."
            }, modifier = Modifier.fillMaxWidth()) { Text("Start screening session") }
        } else {
            SecurityInfoCard("Active session", "Session ${sessionId.take(8)} · started ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(sessionStartedAt!!))}")
            OutlinedTextField(officer, { officer = it }, label = { Text("Officer reference *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(zone, { zone = it }, label = { Text("Venue / screening zone *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(authorization, { authorization = it }, label = { Text("Waiver / authorization reference *") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

            Text("Assessment mode: ${modes[modeIndex].label}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { modeIndex = (modeIndex + modes.size - 1) % modes.size }) { Text("Previous") }
                TextButton(onClick = { modeIndex = (modeIndex + 1) % modes.size }) { Text("Next") }
            }
            Text("Finding: ${findings[findingIndex].label}", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { findingIndex = (findingIndex + findings.size - 1) % findings.size }) { Text("Previous") }
                TextButton(onClick = { findingIndex = (findingIndex + 1) % findings.size }) { Text("Next") }
            }
            OutlinedTextField(radioType, { radioType = it }, label = { Text("Radio type") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(deviceName, { deviceName = it }, label = { Text("Device display name (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(deviceIdentifier, { deviceIdentifier = it }, label = { Text("Local hashed identifier (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedTextField(serviceUuids, { serviceUuids = it }, label = { Text("Observed service UUIDs (comma separated)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(notes, { notes = it }, label = { Text("Technical observations / officer notes") }, modifier = Modifier.fillMaxWidth(), minLines = 3)

            Button(onClick = {
                if (officer.isBlank() || zone.isBlank() || authorization.isBlank()) {
                    status = "Officer, zone, and authorization reference are required."
                } else {
                    scope.launch {
                        runCatching {
                            val now = System.currentTimeMillis()
                            val record = AssessmentRecordFactory.create(
                                id = UUID.randomUUID().toString(),
                                startedAtMillis = sessionStartedAt ?: now,
                                completedAtMillis = now,
                                officerReference = officer.trim(),
                                venueZone = zone.trim(),
                                authorizationReference = authorization.trim(),
                                assessmentMode = modes[modeIndex],
                                radioType = radioType.trim().ifBlank { "Unspecified" },
                                deviceLocalIdentifier = deviceIdentifier.trim().ifBlank { null },
                                deviceDisplayName = deviceName.trim().ifBlank { null },
                                finding = findings[findingIndex],
                                technicalResult = notes.trim().ifBlank { "No additional notes entered." },
                                connectionState = "OFFICER_RECORDED_NOT_INDEPENDENTLY_VERIFIED",
                                serviceUuids = serviceUuids.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                previousRecordDigest = assessmentDao.latestDigest().orEmpty()
                            )
                            assessmentDao.append(record)
                        }.onSuccess {
                            status = "Evidence record saved locally. The result is officer-entered and not independently verified by Android."
                            deviceName = ""
                            deviceIdentifier = ""
                            notes = ""
                            serviceUuids = ""
                        }.onFailure {
                            status = "Could not save record: ${it.message ?: "database error"}"
                        }
                    }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save evidence record") }

            Button(onClick = {
                sessionStartedAt = null
                sessionId = ""
                status = "Session closed. Existing evidence records remain stored locally."
            }, modifier = Modifier.fillMaxWidth()) { Text("End screening session") }
        }

        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Evidence records (${records.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (records.isEmpty()) {
            SecurityInfoCard("No assessment records", "Start a session and save an observation to create a local record.")
        } else {
            Button(onClick = {
                exportText = buildString {
                    appendLine("WhatsAvail assessment evidence export")
                    appendLine("Generated: ${DateFormat.getDateTimeInstance().format(Date())}")
                    appendLine("Records: ${records.size}")
                    appendLine("Technical observations; not an automatic legal determination.")
                    records.forEach { record ->
                        appendLine()
                        appendLine("Record ID: ${record.id}")
                        appendLine("Time: ${record.completedAtMillis ?: record.startedAtMillis}")
                        appendLine("Officer: ${record.officerReference}")
                        appendLine("Zone: ${record.venueZone}")
                        appendLine("Authorization: ${record.authorizationReference}")
                        appendLine("Mode: ${record.assessmentMode}")
                        appendLine("Radio: ${record.radioType}")
                        appendLine("Device: ${record.deviceDisplayName.orEmpty()} / ${record.deviceLocalIdentifier.orEmpty()}")
                        appendLine("Finding: ${record.findingCode}")
                        appendLine("Connection state: ${record.connectionState}")
                        appendLine("Services: ${record.serviceUuids}")
                        appendLine("Notes: ${record.technicalResult}")
                        appendLine("Previous digest: ${record.previousRecordDigest}")
                        appendLine("Record digest: ${record.recordDigest}")
                    }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Prepare evidence export") }

            records.forEach { record ->
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(record.findingCode.replace('_', ' '), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("${record.radioType} · ${record.assessmentMode.replace('_', ' ')}")
                        Text("Officer: ${record.officerReference} · Zone: ${record.venueZone}")
                        Text("Authorization: ${record.authorizationReference}")
                        record.deviceDisplayName?.let { Text("Device: $it") }
                        Text(record.technicalResult)
                        Text("Recorded ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(record.completedAtMillis ?: record.startedAtMillis))}")
                        Text("SHA-256: ${record.recordDigest.take(20)}…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    exportText?.let { text ->
        AlertDialog(
            onDismissRequest = { exportText = null },
            title = { Text("Evidence export") },
            text = { Text("Prepared export with ${records.size} record(s). Share or save it using Android's share sheet. Handle exported evidence under venue retention policy.") },
            confirmButton = {
                TextButton(onClick = {
                    exportText = null
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "WhatsAvail assessment evidence")
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    context.startActivity(Intent.createChooser(send, "Share evidence summary"))
                }) { Text("Share") }
            },
            dismissButton = { TextButton(onClick = { exportText = null }) { Text("Cancel") } }
        )
    }
}


@Composable
private fun SecurityPageColumn(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) { content() }
}

@Composable
private fun SecurityPageHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SecuritySecurityInfoCard(title: String, description: String) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(description, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
