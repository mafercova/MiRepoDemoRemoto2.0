package com.example.fakewhatsapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ConversationAdapter(
    private val onConversationSelected: (ConversationPreview) -> Unit
) : RecyclerView.Adapter<ConversationAdapter.ConversationViewHolder>() {
    private val conversations = mutableListOf<ConversationPreview>()

    fun submitList(items: List<ConversationPreview>) {
        conversations.clear()
        conversations.addAll(items)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConversationViewHolder =
        ConversationViewHolder(
            LayoutInflater.from(parent.context)
                .inflate(R.layout.item_conversation, parent, false)
        )

    override fun onBindViewHolder(holder: ConversationViewHolder, position: Int) {
        holder.bind(conversations[position])
    }

    override fun getItemCount(): Int = conversations.size

    inner class ConversationViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val nameText: TextView = itemView.findViewById(R.id.conversation_name)
        private val lastSeenText: TextView = itemView.findViewById(R.id.conversation_last_seen)
        private val messageText: TextView = itemView.findViewById(R.id.conversation_last_message)

        fun bind(conversation: ConversationPreview) {
            nameText.text = conversation.participant.nombre
            lastSeenText.text = PresenceFormatter.label(
                itemView.context,
                conversation.participant.ultimoAcceso
            )
            messageText.text = conversation.lastMessage?.contenido
                ?: itemView.context.getString(R.string.no_messages)
            itemView.setOnClickListener { onConversationSelected(conversation) }
        }
    }
}
