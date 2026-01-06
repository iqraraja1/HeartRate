package com.truthdare.spinthebottle.ui.adapters

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.truthdare.spinthebottle.R
import com.truthdare.spinthebottle.ui.helper.CategoriesConstants

class SpinWheelCategoriesAdapter (
    private val categories : List<Int>,
): RecyclerView.Adapter<SpinWheelCategoriesAdapter.CategoryViewHolder>(){

    private var selectedPosition: Int = RecyclerView.NO_POSITION

    inner class CategoryViewHolder(itemView: View): RecyclerView.ViewHolder(itemView){


        val categoryTitle : TextView = itemView.findViewById(R.id.tvCategoryTitle)
        val categoryProfile : ImageView = itemView.findViewById(R.id.ivCategories)
        val categoryBacground : LinearLayout = itemView.findViewById(R.id.bgLayout)

        fun bind(category:Int, isSelected: Boolean){
            val context = itemView.context
            categoryTitle.text = getLocalizedCategory(category, context)

            // Images
            when (category) {
                CategoriesConstants.HARD ->
                {
                    categoryProfile.setImageResource(R.drawable.devil)
                    categoryBacground.setBackgroundResource(R.drawable.hard_category)
                }
                CategoriesConstants.FAMILY ->
                {
                    categoryProfile.setImageResource(R.drawable.family)
                    categoryBacground.setBackgroundResource(R.drawable.family_category)
                }
                CategoriesConstants.KIDS  ->
                {
                    categoryProfile.setImageResource(R.drawable.kids)
                    categoryBacground.setBackgroundResource(R.drawable.kids_category)
                }

                CategoriesConstants.TEEN->
                {
                    categoryProfile.setImageResource(R.drawable.teen)
                    categoryBacground.setBackgroundResource(R.drawable.teen_category)
                }
                CategoriesConstants.ADULT->
                {
                    categoryProfile.setImageResource(R.drawable.adult)
                    categoryBacground.setBackgroundResource(R.drawable.hard_category)
                }
                CategoriesConstants.BOYS ->
                {
                    categoryProfile.setImageResource(R.drawable.boys)
                    categoryBacground.setBackgroundResource(R.drawable.boys_category)
                }

                CategoriesConstants.GIRLS ->
                {
                    categoryProfile.setImageResource(R.drawable.girls)
                    categoryBacground.setBackgroundResource(R.drawable.girls_category)
                }
                CategoriesConstants.COUPLE ->
                {
                    categoryProfile.setImageResource(R.drawable.couple)
                    categoryBacground.setBackgroundResource(R.drawable.couple_category)
                }
                CategoriesConstants.CUSTOM ->
                {
                    categoryProfile.setImageResource(R.drawable.pencil_profile)
                    categoryBacground.setBackgroundResource(R.drawable.custom_category)
                }

            }


//            if(isSelected){
//                categoryBacground.foreground = ContextCompat.getDrawable(context, R.drawable.selected_corner_shadow)
//            } else {
//                categoryBacground.foreground = null
//            }
//            itemView.setOnClickListener {
//                val previousPosition = selectedPosition
//                selectedPosition = adapterPosition
//
//                if(previousPosition != RecyclerView.NO_POSITION){
//                    notifyItemChanged(previousPosition)
//                }
//                notifyItemChanged(selectedPosition)
//
//                onCategoryClick(category)
//            }



        }
    }



    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): SpinWheelCategoriesAdapter.CategoryViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.spin_wheel_categories,parent,false)
        return CategoryViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: SpinWheelCategoriesAdapter.CategoryViewHolder,
        position: Int
    ) {

        holder.bind(categories[position],position == selectedPosition)
    }

    override fun getItemCount(): Int = categories.size

    private fun getLocalizedCategory(categoryKey: Int, context: Context): String {
        return when (categoryKey) {
            CategoriesConstants.HARD -> context.getString(R.string.hard)
            CategoriesConstants.FAMILY -> context.getString(R.string.category_family)
            CategoriesConstants.KIDS  -> context.getString(R.string.kids_category)
            CategoriesConstants.TEEN-> context.getString(R.string.teen_category)
            CategoriesConstants.ADULT-> context.getString(R.string.adult_category)
            CategoriesConstants.BOYS -> context.getString(R.string.boys_category)
            CategoriesConstants.GIRLS -> context.getString(R.string.girls_category)
            CategoriesConstants.COUPLE -> context.getString(R.string.couple_category)
            CategoriesConstants.CUSTOM -> context.getString(R.string.custom_category)
            else      -> ""  // categorykey
        }
    }



}