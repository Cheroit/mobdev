package io.github.mobdev

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class Contact(
    val id: Long,
    val name: String?,
    val phoneNumber: String?,
    val email: String?,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ContactsTheme {
                ContactsApp()
            }
        }
    }
}

@Composable
private fun ContactsApp() {
    val context = LocalContext.current
    var selectedContact by remember { mutableStateOf<Contact?>(null) }
    var hasPermission by remember {
        mutableStateOf(context.hasContactsPermission())
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasPermission) {
            permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    ContactsScreen(
        hasPermission = hasPermission,
        onRequestPermission = {
            permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
        },
        onContactClick = { contact ->
            selectedContact = contact
        },
    )

    selectedContact?.let { contact ->
        ContactDetailsDialog(
            contact = contact,
            onDismiss = { selectedContact = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactsScreen(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onContactClick: (Contact) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.contacts_title)) },
            )
        },
    ) { paddingValues ->
        if (!hasPermission) {
            PermissionState(
                paddingValues = paddingValues,
                onRequestPermission = onRequestPermission,
            )
            return@Scaffold
        }

        val context = LocalContext.current
        val contactsResult by produceState<ContactsResult>(
            initialValue = ContactsResult.Loading,
            key1 = hasPermission,
        ) {
            value = ContactsResult.Loading
            value = withContext(Dispatchers.IO) {
                ContactsResult.Success(loadContacts(context))
            }
        }

        when (val result = contactsResult) {
            ContactsResult.Loading -> LoadingState(paddingValues)
            is ContactsResult.Success -> {
                if (result.contacts.isEmpty()) {
                    EmptyState(
                        paddingValues = paddingValues,
                        message = stringResource(R.string.contacts_empty),
                    )
                } else {
                    ContactsList(
                        contacts = result.contacts,
                        paddingValues = paddingValues,
                        onContactClick = onContactClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionState(
    paddingValues: PaddingValues,
    onRequestPermission: () -> Unit,
) {
    EmptyState(
        paddingValues = paddingValues,
        message = stringResource(R.string.contacts_permission_required),
        secondaryMessage = stringResource(R.string.contacts_permission_denied),
        actionText = stringResource(R.string.contacts_permission_button),
        onActionClick = onRequestPermission,
    )
}

@Composable
private fun LoadingState(paddingValues: PaddingValues) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = stringResource(R.string.contacts_loading))
        }
    }
}

@Composable
private fun EmptyState(
    paddingValues: PaddingValues,
    message: String,
    secondaryMessage: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
            )
            secondaryMessage?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (actionText != null && onActionClick != null) {
                TextButton(onClick = onActionClick) {
                    Text(text = actionText)
                }
            }
        }
    }
}

@Composable
private fun ContactsList(
    contacts: List<Contact>,
    paddingValues: PaddingValues,
    onContactClick: (Contact) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = paddingValues.calculateTopPadding() + 16.dp,
            end = 16.dp,
            bottom = paddingValues.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(
            items = contacts,
            key = { contact -> contact.id },
        ) { contact ->
            ContactItem(
                contact = contact,
                onClick = { onContactClick(contact) },
            )
        }
    }
}

@Composable
private fun ContactItem(
    contact: Contact,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = contact.name.orNameFallback(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ContactMetaRow(
    label: String,
    value: String,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$label:",
            fontWeight = FontWeight.Medium,
        )
        Text(text = value)
    }
}

@Composable
private fun ContactDetailsDialog(
    contact: Contact,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.contact_details_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = contact.name.orNameFallback(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                ContactMetaRow(
                    label = stringResource(R.string.contact_phone),
                    value = contact.phoneNumber.orMissingValue(),
                )
                ContactMetaRow(
                    label = stringResource(R.string.contact_email),
                    value = contact.email.orMissingValue(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.close))
            }
        },
    )
}

private fun loadContacts(context: Context): List<Contact> {
    val resolver = context.contentResolver
    val contactsById = linkedMapOf<Long, MutableContact>()
    val projection = arrayOf(
        ContactsContract.Data.CONTACT_ID,
        ContactsContract.Contacts.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
        ContactsContract.CommonDataKinds.Email.ADDRESS,
        ContactsContract.Data.MIMETYPE,
    )

    resolver.query(
        ContactsContract.Data.CONTENT_URI,
        projection,
        "${ContactsContract.Data.MIMETYPE} IN (?, ?)",
        arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
        ),
        "${ContactsContract.Contacts.DISPLAY_NAME} COLLATE NOCASE ASC",
    )?.use { cursor ->
        val contactIdIndex = cursor.getColumnIndexOrThrow(ContactsContract.Data.CONTACT_ID)
        val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.Contacts.DISPLAY_NAME)
        val phoneIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val emailIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Email.ADDRESS)
        val mimeTypeIndex = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)

        while (cursor.moveToNext()) {
            val contactId = cursor.getLong(contactIdIndex)
            val item = contactsById.getOrPut(contactId) {
                MutableContact(id = contactId)
            }

            val displayName = cursor.getString(nameIndex)
            if (!displayName.isNullOrBlank()) {
                item.name = displayName
            }

            when (cursor.getString(mimeTypeIndex)) {
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                    val phoneNumber = cursor.getString(phoneIndex)
                    if (!phoneNumber.isNullOrBlank()) {
                        item.phoneNumber = phoneNumber
                    }
                }

                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                    val email = cursor.getString(emailIndex)
                    if (!email.isNullOrBlank()) {
                        item.email = email
                    }
                }
            }
        }
    }

    return contactsById.values
        .map { contact ->
            Contact(
                id = contact.id,
                name = contact.name,
                phoneNumber = contact.phoneNumber,
                email = contact.email,
            )
        }
        .sortedBy { contact -> contact.name ?: "" }
}

private fun Context.hasContactsPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.READ_CONTACTS,
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
private fun String?.orNameFallback(): String {
    return if (this.isNullOrBlank()) {
        stringResource(R.string.contact_name_missing)
    } else {
        this
    }
}

@Composable
private fun String?.orMissingValue(): String {
    return if (this.isNullOrBlank()) {
        stringResource(R.string.contact_value_missing)
    } else {
        this
    }
}

private data class MutableContact(
    val id: Long,
    var name: String? = null,
    var phoneNumber: String? = null,
    var email: String? = null,
)

private sealed interface ContactsResult {
    data object Loading : ContactsResult
    data class Success(val contacts: List<Contact>) : ContactsResult
}

@Preview(showBackground = true)
@Composable
private fun ContactCardPreview() {
    ContactsTheme {
        ContactItem(
            contact = Contact(
                id = 1L,
                name = "Иван Петров",
                phoneNumber = "+7 999 123-45-67",
                email = "ivan@example.com",
            ),
            onClick = {},
        )
    }
}
