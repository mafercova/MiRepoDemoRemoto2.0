package com.example.fakewhatsapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class MessageAdapter : RecyclerView.Adapter<MessageAdapter.MessageViewHolder>() {
    private val messages = mutableListOf<Message>()
    var currentUserId: String? = null

    fun submitList(items: List<Message>) {
        messages.clear()
        messages.addAll(items)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder =
        MessageViewHolder(
            LayoutInflater.from(parent.context).inflate(R.layout.item_message, parent, false)
        )

    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(messages[position], currentUserId)
    }

    override fun getItemCount(): Int = messages.size

    class MessageViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val contentText: TextView = itemView.findViewById(R.id.message_content)
        private val stateText: TextView = itemView.findViewById(R.id.message_state)

        fun bind(message: Message, currentUserId: String?) {
            contentText.text = message.contenido
            if (message.remitenteId != currentUserId) {
                stateText.visibility = View.GONE
                return
            }
            stateText.visibility = View.VISIBLE
            stateText.text = when {
                message.leidoEn != null -> "✓✓"
                message.recibidoEn != null -> "✓✓"
                else -> "✓"
            }
            stateText.setTextColor(
                if (message.leidoEn != null) 0xff1976d2.toInt() else 0xff666666.toInt()
            )
        }
    }
}
