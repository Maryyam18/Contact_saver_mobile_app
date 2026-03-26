package com.example.contact_app_recycler_view

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ContactAdapter(
    private val contactList: MutableList<Contact>,
    private val listener: OnContactActionListener
) : RecyclerView.Adapter<ContactAdapter.ContactViewHolder>() {

    // Master list used as source of truth for filtering/sorting
    private val masterList = mutableListOf<Contact>()

    init {
        masterList.addAll(contactList)
    }

    interface OnContactActionListener {
        fun onItemClick(position: Int)
        fun onEditClick(position: Int)
        fun onDeleteClick(position: Int)
    }

    class ContactViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivProfileImage: ImageView = itemView.findViewById(R.id.ivProfileImage)
        val tvContactName: TextView = itemView.findViewById(R.id.tvContactName)
        val tvContactPhone: TextView = itemView.findViewById(R.id.tvContactPhone)
        val btnEdit: Button = itemView.findViewById(R.id.btnEdit)
        val btnDelete: Button = itemView.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.activity_item_contact, parent, false)
        return ContactViewHolder(view)
    }

    override fun onBindViewHolder(holder: ContactViewHolder, position: Int) {
        val contact = contactList[position]

        holder.tvContactName.text = contact.name
        holder.tvContactPhone.text = contact.phone

        // Load profile image or show default
        if (!contact.imageUri.isNullOrEmpty()) {
            try {
                holder.ivProfileImage.setImageURI(Uri.parse(contact.imageUri))
            } catch (e: Exception) {
                holder.ivProfileImage.setImageResource(R.drawable.ic_default_avatar)
            }
        } else {
            holder.ivProfileImage.setImageResource(R.drawable.ic_default_avatar)
        }

        holder.itemView.setOnClickListener {
            listener.onItemClick(position)
        }
        holder.btnEdit.setOnClickListener {
            listener.onEditClick(position)
        }
        holder.btnDelete.setOnClickListener {
            listener.onDeleteClick(position)
        }
    }

    override fun getItemCount(): Int = contactList.size

    /** Call this after any add/delete/load so masterList stays in sync */
    fun refreshMasterList() {
        masterList.clear()
        masterList.addAll(contactList)
    }

    /** Filter displayed list by name or phone. Empty query = show all. */
    fun filter(query: String) {
        contactList.clear()
        if (query.trim().isEmpty()) {
            contactList.addAll(masterList)
        } else {
            val q = query.trim().lowercase()
            contactList.addAll(
                masterList.filter {
                    it.name.lowercase().contains(q) || it.phone.contains(q)
                }
            )
        }
        notifyDataSetChanged()
    }

    /** Sort both masterList and displayed list A→Z by name */
    fun sortByName() {
        masterList.sortBy { it.name.lowercase() }
        contactList.clear()
        contactList.addAll(masterList)
        notifyDataSetChanged()
    }
}