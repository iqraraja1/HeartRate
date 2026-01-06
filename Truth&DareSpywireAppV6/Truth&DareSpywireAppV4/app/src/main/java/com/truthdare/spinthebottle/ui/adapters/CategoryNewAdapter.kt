package com.truthdare.spinthebottle.ui.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.helper.CategoriesConstants

class CategoryNewAdapter(
    private val categories: List<Int>,
    private val onCategoryClick: (Int) -> Unit
) : RecyclerView.Adapter<CategoryNewAdapter.CategoryViewHolder>() {

    private val categoryImages = mapOf(
        CategoriesConstants.HARD to R.drawable.devil,
        CategoriesConstants.FAMILY to R.drawable.family,
        CategoriesConstants.KIDS to R.drawable.kids,
        CategoriesConstants.TEEN to R.drawable.teen,
        CategoriesConstants.ADULT to R.drawable.adult,
        CategoriesConstants.BOYS to R.drawable.boys,
        CategoriesConstants.GIRLS to R.drawable.girls,
        CategoriesConstants.COUPLE to R.drawable.couple,
        CategoriesConstants.CUSTOM to R.drawable.add_custom_q_profile
    )

    inner class CategoryViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val title: TextView = itemView.findViewById(R.id.tvCardTitle)
        private val image: ImageView = itemView.findViewById(R.id.ivDevil)
        private val description: TextView = itemView.findViewById(R.id.tvCategoryDescription)

        init {
            itemView.setOnClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    onCategoryClick(categories[position])
                }
            }
        }

        fun bind(category: Int) {
            val context = itemView.context
            title.text = getLocalizedCategory(category, context)
            description.text = getLocalizedTagline(category, context)
            image.setImageResource(categoryImages[category] ?: R.drawable.add_custom_q_profile)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.category_items, parent, false)
        return CategoryViewHolder(view)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) =
        holder.bind(categories[position])

    override fun getItemCount() = categories.size

    private fun getLocalizedCategory(categoryKey: Int, context: Context): String = context.getString(
        when (categoryKey) {
            CategoriesConstants.HARD -> R.string.hard
            CategoriesConstants.FAMILY -> R.string.category_family
            CategoriesConstants.KIDS -> R.string.kids_category
            CategoriesConstants.TEEN -> R.string.teen_category
            CategoriesConstants.ADULT -> R.string.adult_category
            CategoriesConstants.BOYS -> R.string.boys_category
            CategoriesConstants.GIRLS -> R.string.girls_category
            CategoriesConstants.COUPLE -> R.string.couple_category
            CategoriesConstants.CUSTOM -> R.string.custom_category
            else -> R.string.unknown_category
        }
    )

    private fun getLocalizedTagline(categoryKey: Int, context: Context): String = context.getString(
        when (categoryKey) {
            CategoriesConstants.HARD -> R.string.category_hard_tagline
            CategoriesConstants.FAMILY -> R.string.category_family_tagline
            CategoriesConstants.KIDS -> R.string.category_kids_tagline
            CategoriesConstants.TEEN -> R.string.category_teen_tagline
            CategoriesConstants.ADULT -> R.string.category_adult_tagline
            CategoriesConstants.BOYS -> R.string.category_boys_tagline
            CategoriesConstants.GIRLS -> R.string.category_girls_tagline
            CategoriesConstants.COUPLE -> R.string.category_couple_tagline
            CategoriesConstants.CUSTOM -> R.string.category_custom_tagline
            else -> R.string.unknown_tagline
        }
    )
}
