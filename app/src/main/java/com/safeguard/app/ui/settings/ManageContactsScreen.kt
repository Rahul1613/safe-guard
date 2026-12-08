package com.safeguard.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.safeguard.app.R
import com.safeguard.app.ui.onboarding.screens.ContactsScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageContactsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contacts by viewModel.contacts.collectAsState()
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_contacts_title), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        ContactsScreen(
            contacts = contacts,
            onAddContact = { name, phone, telegramId ->
                viewModel.addContact(name, phone, telegramId)
            },
            onDeleteContact = { contact ->
                viewModel.deleteContact(contact)
            },
            onEditContact = { contact ->
                viewModel.updateContact(contact)
            },
            onVerifyContact = { contact, verified ->
                viewModel.setContactVerified(contact, verified)
                Toast.makeText(
                    context,
                    if (verified) "${contact.name} marked as Verified" else "${contact.name} marked as Unverified",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onSendTestSms = { contact ->
                viewModel.sendVerificationTestAlert(contact) { success ->
                    Toast.makeText(
                        context,
                        if (success) "Test SMS sent to ${contact.name}" else "Failed to send test SMS (check SMS permission/SIM)",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}
