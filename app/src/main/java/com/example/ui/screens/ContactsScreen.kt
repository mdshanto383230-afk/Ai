package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.automation.DeviceContact
import com.example.ui.components.ContactItemCard
import com.example.ui.theme.AuraError
import com.example.ui.theme.AuraPrimary
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldGreen
import com.example.ui.viewmodel.AssistantViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ContactsScreen(
    viewModel: AssistantViewModel,
    onRequestContactsPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quickContacts by viewModel.quickContacts.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    var deviceContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedFilterTab by remember { mutableIntStateOf(0) } // 0: All Device Contacts, 1: Quick Contacts, 2: Keypad Dialer

    val hasContactsPermission by viewModel.hasContactsPermission.collectAsState()

    // Reload contacts off the main thread on query or permission change
    LaunchedEffect(searchQuery, hasContactsPermission) {
        if (hasContactsPermission) {
            deviceContacts = withContext(Dispatchers.IO) {
                if (searchQuery.isBlank()) {
                    viewModel.contactsManager.getAllContacts(80)
                } else {
                    viewModel.contactsManager.searchContacts(searchQuery)
                }
            }
        } else {
            deviceContacts = emptyList()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("contacts_screen")
    ) {
        // Tab row: All Contacts / Quick Saved / Dialer
        ScrollableTabRow(
            selectedTabIndex = selectedFilterTab,
            edgePadding = 16.dp,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Tab(
                selected = selectedFilterTab == 0,
                onClick = { selectedFilterTab = 0 },
                text = { Text("ফোনের কন্টাক্টস (${deviceContacts.size})", fontSize = 13.sp) }
            )
            Tab(
                selected = selectedFilterTab == 1,
                onClick = { selectedFilterTab = 1 },
                text = { Text("দ্রুত ডায়াল / ফেভারিট (${quickContacts.size})", fontSize = 13.sp) }
            )
            Tab(
                selected = selectedFilterTab == 2,
                onClick = { selectedFilterTab = 2 },
                text = { Text("ডায়াল প্যাড", fontSize = 13.sp) }
            )
        }

        if (selectedFilterTab != 2) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("contact_search_input"),
                placeholder = { Text("নাম বা ফোন নম্বর দিয়ে কন্টাক্ট খুঁজুন...") },
                leadingIcon = {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            // Permission warning if not granted
            if (!hasContactsPermission) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = AuraPrimary.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "কন্টাক্ট পারমিশন প্রয়োজন",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "ফোনের কন্টাক্ট লিস্ট দেখতে ও ভয়েস দিয়ে কল দিতে পারমিশন দিন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onRequestContactsPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = AuraPrimary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("অনুমতি দিন", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        when (selectedFilterTab) {
            0 -> {
                // Device Contacts List
                Box(modifier = Modifier.fillMaxSize()) {
                    if (deviceContacts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (hasContactsPermission) "কোনো কন্টাক্ট পাওয়া যায়নি" else "কন্টাক্ট দেখতে পারমিশন দিন",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(deviceContacts, key = { it.id + it.phoneNumber }) { contact ->
                                ContactItemCard(
                                    name = contact.name,
                                    phoneNumber = contact.phoneNumber,
                                    onCallClick = { viewModel.makeCall(contact.phoneNumber, contact.name) },
                                    onSmsClick = { viewModel.sendSms(contact.phoneNumber, "হ্যালো", contact.name) }
                                )
                            }
                        }
                    }

                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(20.dp)
                            .testTag("add_quick_contact_fab"),
                        containerColor = AuraPrimary,
                        contentColor = Color.White
                    ) {
                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = "Add Contact")
                    }
                }
            }

            1 -> {
                // Quick Contacts (Room DB)
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(quickContacts, key = { it.id }) { qc ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(if (qc.isEmergencyContact) AuraError else AuraPrimary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (qc.isEmergencyContact) Icons.Default.Star else Icons.Default.Call,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = qc.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (qc.banglaAlias.isNotBlank()) {
                                            Text(
                                                text = "ভয়েস কমান্ড: \"${qc.banglaAlias}\"",
                                                fontSize = 12.sp,
                                                color = CyanAccent
                                            )
                                        }
                                        Text(
                                            text = qc.phoneNumber,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(onClick = { viewModel.makeCall(qc.phoneNumber, qc.name) }) {
                                        Icon(
                                            imageVector = Icons.Default.Call,
                                            contentDescription = "Call",
                                            tint = EmeraldGreen
                                        )
                                    }

                                    IconButton(onClick = { viewModel.deleteQuickContact(qc) }) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    FloatingActionButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(20.dp),
                        containerColor = AuraPrimary,
                        contentColor = Color.White
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Contact")
                    }
                }
            }

            2 -> {
                // Keypad Dialer
                DialerPadView(onCall = { number -> viewModel.makeCall(number) })
            }
        }
    }

    // Add Quick Contact Dialog
    if (showAddDialog) {
        var newName by remember { mutableStateOf("") }
        var newAlias by remember { mutableStateOf("") }
        var newPhone by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("নতুন কন্টাক্ট সংরক্ষণ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("নাম") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newAlias,
                        onValueChange = { newAlias = it },
                        label = { Text("বাংলা ভয়েস উপনাম (যেমন: মা, বাবা, ভাই)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newPhone,
                        onValueChange = { newPhone = it },
                        label = { Text("ফোন নম্বর") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newName.isNotBlank() && newPhone.isNotBlank()) {
                            viewModel.addQuickContact(newName, newAlias, newPhone)
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AuraPrimary)
                ) {
                    Text("সংরক্ষণ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
fun DialerPadView(onCall: (String) -> Unit) {
    var dialNumber by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Dial number display
        Text(
            text = dialNumber.ifBlank { "নম্বর ডায়াল করুন" },
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = if (dialNumber.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        // Keypad buttons grid 1-9, *, 0, #
        val keys = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("*", "0", "#")
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keys.forEach { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    row.forEach { digit ->
                        OutlinedButton(
                            onClick = { dialNumber += digit },
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp),
                            shape = CircleShape
                        ) {
                            Text(digit, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Action row: Clear, Call
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { if (dialNumber.isNotEmpty()) dialNumber = dialNumber.dropLast(1) },
                enabled = dialNumber.isNotEmpty()
            ) {
                Icon(
                    imageVector = Icons.Default.Clear,
                    contentDescription = "Backspace",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ElevatedButton(
                onClick = { if (dialNumber.isNotBlank()) onCall(dialNumber) },
                modifier = Modifier
                    .size(68.dp)
                    .testTag("dialer_call_btn"),
                shape = CircleShape,
                colors = ButtonDefaults.elevatedButtonColors(
                    containerColor = EmeraldGreen,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call",
                    modifier = Modifier.size(30.dp)
                )
            }

            Spacer(modifier = Modifier.size(48.dp))
        }
    }
}
