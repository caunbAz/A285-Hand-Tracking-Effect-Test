package com.ag.sampleadsfirstflow.ui.feature

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.ag.sampleadsfirstflow.databinding.ItemFeatureBinding
import com.ag.sampleadsfirstflow.model.FeatureModel

class FeatureAdapter(
    private val onSelectedItem: () -> Unit,
) : ListAdapter<FeatureModel, FeatureAdapter.FeatureViewHolder>(
    object : DiffUtil.ItemCallback<FeatureModel>() {
        override fun areItemsTheSame(oldItem: FeatureModel, newItem: FeatureModel): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: FeatureModel, newItem: FeatureModel): Boolean {
            return oldItem == newItem
        }
    }
) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FeatureViewHolder {
        return FeatureViewHolder(
            ItemFeatureBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: FeatureViewHolder, position: Int) {
        holder.bindView(getItem(position))
    }

    inner class FeatureViewHolder(private val binding: ItemFeatureBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bindView(item: FeatureModel) {
            binding.tvTitle.setText(item.title)
            binding.ctlContainer.isSelected = item.isSelected
            binding.ctlContainer.setOnClickListener {
                // One answer at a time: the options are drawn as radio buttons.
                currentList.forEach { it.isSelected = it === item }
                notifyItemRangeChanged(0, itemCount)
                onSelectedItem()
            }
        }
    }
}
