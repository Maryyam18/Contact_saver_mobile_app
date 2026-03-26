package com.example.contact_app_recycler_view

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity(), ContactAdapter.OnContactActionListener {

    private lateinit var etName: EditText
    private lateinit var etPhone: EditText
    private lateinit var btnSave: Button
    private lateinit var btnLoadContacts: Button
    private lateinit var btnSort: Button
    private lateinit var etSearch: EditText
    private lateinit var ivProfilePreview: ImageView
    private lateinit var btnPickImage: Button
    private lateinit var recyclerViewContacts: RecyclerView

    private lateinit var contactAdapter: ContactAdapter
    private val contactList = mutableListOf<Contact>()

    // URI selected for the "add contact" form
    private var selectedImageUri: String? = null

    // URI selected inside the "edit contact" dialog
    private var editDialogImageUri: String? = null
    private var ivEditProfileRef: ImageView? = null

    // ── Image picker: Add Contact form ───────────────────────────────────────
    private val pickImageAdd =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                selectedImageUri = it.toString()
                ivProfilePreview.setImageURI(it)
            }
        }

    // ── Image picker: Edit Contact dialog ────────────────────────────────────
    private val pickImageEdit =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            uri?.let {
                editDialogImageUri = it.toString()
                ivEditProfileRef?.setImageURI(it)
            }
        }

    // ── READ_CONTACTS permission launcher ────────────────────────────────────
    private val requestContactsPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) loadContactsFromPhone()
            else Toast.makeText(this, "Contacts permission denied", Toast.LENGTH_SHORT).show()
        }

    // ── onCreate ─────────────────────────────────────────────────────────────
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        etName             = findViewById(R.id.etName)
        etPhone            = findViewById(R.id.etPhone)
        btnSave            = findViewById(R.id.btnSave)
        btnLoadContacts    = findViewById(R.id.btnLoadContacts)
        btnSort            = findViewById(R.id.btnSort)
        etSearch           = findViewById(R.id.etSearch)
        ivProfilePreview   = findViewById(R.id.ivProfilePreview)
        btnPickImage       = findViewById(R.id.btnPickImage)
        recyclerViewContacts = findViewById(R.id.recyclerViewContacts)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        // 2-column grid
        contactAdapter = ContactAdapter(contactList, this)
        recyclerViewContacts.layoutManager = GridLayoutManager(this, 2)
        recyclerViewContacts.adapter = contactAdapter

        btnSave.setOnClickListener         { saveContact() }
        btnLoadContacts.setOnClickListener { checkPermissionAndLoadContacts() }
        btnPickImage.setOnClickListener    { pickImageAdd.launch("image/*") }
        btnSort.setOnClickListener {
            contactAdapter.sortByName()
            Toast.makeText(this, "Sorted A → Z", Toast.LENGTH_SHORT).show()
        }

        // Real-time search
        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                contactAdapter.filter(s.toString())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    // ── Save new contact ──────────────────────────────────────────────────────
    private fun saveContact() {
        val name  = etName.text.toString().trim()
        val phone = etPhone.text.toString().trim()

        if (!validateInputs(name, phone, etName, etPhone)) return

        val contact = Contact(name, phone, selectedImageUri)
        contactList.add(contact)
        contactAdapter.refreshMasterList()
        contactAdapter.notifyItemInserted(contactList.size - 1)
        recyclerViewContacts.scrollToPosition(contactList.size - 1)

        Toast.makeText(this, "Contact saved successfully", Toast.LENGTH_SHORT).show()

        etName.text.clear()
        etPhone.text.clear()
        selectedImageUri = null
        ivProfilePreview.setImageResource(R.drawable.ic_default_avatar)
        etName.requestFocus()
    }

    // ── Input validation ──────────────────────────────────────────────────────
    private fun validateInputs(
        name: String, phone: String,
        nameInput: EditText, phoneInput: EditText
    ): Boolean {
        var valid = true
        if (name.isEmpty()) {
            nameInput.error = "Name is required"
            valid = false
        }
        if (phone.isEmpty()) {
            phoneInput.error = "Phone number is required"
            valid = false
        } else if (phone.length < 10 || !phone.all { it.isDigit() || it == '+' }) {
            phoneInput.error = "Enter a valid phone number"
            valid = false
        }
        return valid
    }

    // ── Adapter callbacks ─────────────────────────────────────────────────────
    override fun onItemClick(position: Int) {
        val c = contactList[position]
        Toast.makeText(this, "Name: ${c.name}\nPhone: ${c.phone}", Toast.LENGTH_SHORT).show()
    }

    override fun onEditClick(position: Int) {
        showEditDialog(position)
    }

    override fun onDeleteClick(position: Int) {
        showDeleteDialog(position)
    }

    // ── Delete dialog ─────────────────────────────────────────────────────────
    private fun showDeleteDialog(position: Int) {
        AlertDialog.Builder(this)
            .setTitle("Delete Contact")
            .setMessage("Are you sure you want to delete this contact?")
            .setPositiveButton("Yes") { _, _ ->
                contactList.removeAt(position)
                contactAdapter.refreshMasterList()
                contactAdapter.notifyItemRemoved(position)
                contactAdapter.notifyItemRangeChanged(position, contactList.size)
                Toast.makeText(this, "Contact deleted", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("No", null)
            .show()
    }

    // ── Edit dialog ───────────────────────────────────────────────────────────
    private fun showEditDialog(position: Int) {
        val contact    = contactList[position]
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.activity_dialog_edit_item, null)

        val etEditName   = dialogView.findViewById<EditText>(R.id.etEditName)
        val etEditPhone  = dialogView.findViewById<EditText>(R.id.etEditPhone)
        val ivEditImg    = dialogView.findViewById<ImageView>(R.id.ivEditProfilePreview)
        val btnChangeImg = dialogView.findViewById<Button>(R.id.btnChangeImage)

        // Pre-fill fields
        etEditName.setText(contact.name)
        etEditPhone.setText(contact.phone)
        editDialogImageUri = contact.imageUri
        ivEditProfileRef   = ivEditImg

        if (!contact.imageUri.isNullOrEmpty()) {
            ivEditImg.setImageURI(Uri.parse(contact.imageUri))
        } else {
            ivEditImg.setImageResource(R.drawable.ic_default_avatar)
        }

        btnChangeImg.setOnClickListener { pickImageEdit.launch("image/*") }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Edit Contact")
            .setView(dialogView)
            .setPositiveButton("Update", null) // set null to prevent auto-dismiss
            .setNegativeButton("Cancel", null)
            .create()

        dialog.show()

        // Override positive button so we can validate before dismissing
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val updatedName  = etEditName.text.toString().trim()
            val updatedPhone = etEditPhone.text.toString().trim()

            if (validateInputs(updatedName, updatedPhone, etEditName, etEditPhone)) {
                contact.name     = updatedName
                contact.phone    = updatedPhone
                contact.imageUri = editDialogImageUri
                contactAdapter.refreshMasterList()
                contactAdapter.notifyItemChanged(position)
                Toast.makeText(this, "Contact updated", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }
    }

    // ── Load contacts from phone ──────────────────────────────────────────────
    private fun checkPermissionAndLoadContacts() {
        when {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED -> {
                loadContactsFromPhone()
            }
            shouldShowRequestPermissionRationale(Manifest.permission.READ_CONTACTS) -> {
                AlertDialog.Builder(this)
                    .setTitle("Permission Required")
                    .setMessage("This app needs permission to read your contacts.")
                    .setPositiveButton("Grant") { _, _ ->
                        requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
                    }
                    .setNegativeButton("Deny", null)
                    .show()
            }
            else -> requestContactsPermission.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    private fun loadContactsFromPhone() {
        val loaded = mutableListOf<Contact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )

        contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection, null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )?.use { cursor ->
            val nameIdx  = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val phoneIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext()) {
                val name  = cursor.getString(nameIdx)  ?: ""
                val phone = cursor.getString(phoneIdx) ?: ""
                if (name.isNotBlank() && phone.isNotBlank()) {
                    loaded.add(Contact(name, phone))
                }
            }
        }

        if (loaded.isEmpty()) {
            Toast.makeText(this, "No contacts found on your phone", Toast.LENGTH_SHORT).show()
            return
        }

        contactList.clear()
        contactList.addAll(loaded)
        contactAdapter.refreshMasterList()
        contactAdapter.notifyDataSetChanged()
        Toast.makeText(this, "${loaded.size} contacts loaded", Toast.LENGTH_SHORT).show()
    }
}