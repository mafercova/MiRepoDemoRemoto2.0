package com.example.fakewhatsapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ProfileAdapter(
    private val onProfileSelected: (Profile) -> Unit
) : RecyclerView.Adapter<ProfileAdapter.ProfileViewHolder>() {
    private val profiles = mutableListOf<Profile>()

    fun submitList(items: List<Profile>) {
        profiles.clear()
        profiles.addAll(items)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProfileViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_profile, parent, false)
        return ProfileViewHolder(view)
    }

    override fun onBindViewHolder(holder: ProfileViewHolder, position: Int) {
        holder.bind(profiles[position])
    }

    override fun getItemCount(): Int = profiles.size

    inner class ProfileViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameText: TextView = itemView.findViewById(R.id.profile_name)
        private val statusText: TextView = itemView.findViewById(R.id.profile_status)

        fun bind(profile: Profile) {
            nameText.text = profile.nombre
            statusText.text = PresenceFormatter.label(itemView.context, profile.ultimoAcceso)
            itemView.setOnClickListener { onProfileSelected(profile) }
        }
    }
}
