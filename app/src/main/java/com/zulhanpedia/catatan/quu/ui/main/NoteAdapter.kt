package com.zulhanpedia.catatan.quu.ui.main

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.zulhanpedia.catatan.quu.data.local.NoteEntity
import com.zulhanpedia.catatan.quu.databinding.ItemNoteBinding
import com.zulhanpedia.catatan.quu.util.DateHelper

class NoteAdapter(
    private val onClick: (NoteEntity) -> Unit,
    private val onTogglePin: (NoteEntity) -> Unit,
    private val onShare: (NoteEntity) -> Unit,
    private val onDelete: (NoteEntity) -> Unit
) : ListAdapter<NoteEntity, NoteAdapter.NoteViewHolder>(DIFF_CALLBACK) {

    inner class NoteViewHolder(private val binding: ItemNoteBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(note: NoteEntity) {
            binding.tvTitle.text = note.title
            binding.tvSummary.text = note.getSummaryText()
            binding.tvMeta.text = "${note.category} · ${DateHelper.formatShort(note.day, note.month, note.year)}"

            val color = try {
                Color.parseColor(note.colorHex)
            } catch (_: Exception) {
                Color.parseColor("#2563EB")
            }
            binding.viewColorDot.background.mutate().setTint(color)

            binding.tvModeTag.visibility = if (note.isChecklist) View.VISIBLE else View.GONE
            binding.ivPinIndicator.visibility = if (note.isPinned) View.VISIBLE else View.GONE
            binding.btnPin.alpha = if (note.isPinned) 1.0f else 0.45f

            binding.root.setOnClickListener { onClick(note) }
            binding.btnPin.setOnClickListener { onTogglePin(note) }
            binding.btnShare.setOnClickListener { onShare(note) }
            binding.btnDelete.setOnClickListener { onDelete(note) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val binding = ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return NoteViewHolder(binding)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<NoteEntity>() {
            override fun areItemsTheSame(oldItem: NoteEntity, newItem: NoteEntity) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: NoteEntity, newItem: NoteEntity) =
                oldItem == newItem
        }
    }
}
