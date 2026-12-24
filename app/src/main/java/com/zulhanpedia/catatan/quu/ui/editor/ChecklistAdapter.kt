package com.zulhanpedia.catatan.quu.ui.editor

import android.graphics.Paint
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.zulhanpedia.catatan.quu.data.model.ChecklistItem
import com.zulhanpedia.catatan.quu.databinding.ItemChecklistEditBinding

class ChecklistAdapter(
    private val items: MutableList<ChecklistItem>
) : RecyclerView.Adapter<ChecklistAdapter.VH>() {

    inner class VH(val binding: ItemChecklistEditBinding) : RecyclerView.ViewHolder(binding.root) {
        var watcher: TextWatcher? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val binding = ItemChecklistEditBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VH(binding)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        val binding = holder.binding

        holder.watcher?.let { binding.etItemText.removeTextChangedListener(it) }
        binding.cbDone.setOnCheckedChangeListener(null)

        binding.cbDone.isChecked = item.checked
        binding.etItemText.setText(item.text)
        applyStrike(binding.etItemText, item.checked)

        binding.cbDone.setOnCheckedChangeListener { _, isChecked ->
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                items[pos] = items[pos].copy(checked = isChecked)
                applyStrike(binding.etItemText, isChecked)
            }
        }

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    items[pos] = items[pos].copy(text = s?.toString() ?: "")
                }
            }
        }
        binding.etItemText.addTextChangedListener(watcher)
        holder.watcher = watcher

        binding.btnRemoveItem.setOnClickListener {
            val pos = holder.bindingAdapterPosition
            if (pos != RecyclerView.NO_POSITION) {
                items.removeAt(pos)
                notifyItemRemoved(pos)
                notifyItemRangeChanged(pos, items.size - pos)
            }
        }
    }

    override fun getItemCount(): Int = items.size

    fun addEmptyItem() {
        items.add(ChecklistItem(text = "", checked = false))
        notifyItemInserted(items.size - 1)
    }

    fun getCleanItems(): List<ChecklistItem> =
        items.filter { it.text.isNotBlank() }

    private fun applyStrike(view: android.widget.EditText, checked: Boolean) {
        view.paintFlags = if (checked) {
            view.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
        } else {
            view.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
        }
        view.alpha = if (checked) 0.55f else 1.0f
    }
}
