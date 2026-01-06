package com.example.widgets.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.widgets.R
import com.example.widgets.adapters.MoodPagerAdapter.MoodViewHolder
import com.example.widgets.data.MoodTracker
import com.example.widgets.databinding.ListOfMoodBinding
import com.example.widgets.helpers.MoodType
import java.text.SimpleDateFormat
import java.util.*

class MoodListAdapter : RecyclerView.Adapter<MoodListAdapter.MoodViewHolder>() {

    private var moodList = listOf<MoodTracker>()
    private val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    // Callbacks for delete/edit
    private var deleteListener: ((MoodTracker) -> Unit)? = null
    private var editListener: ((MoodTracker) -> Unit)? = null


    inner class MoodViewHolder(val binding: ListOfMoodBinding)
        : RecyclerView.ViewHolder(binding.root) {


//            binding.tvDateTime.text = sdf.format(mood.moodDate)

        fun bind(mood: MoodTracker) {
            val emojiRes = when (mood.moodType) {
                MoodType.SAD -> R.drawable.sad_linear_emoji
                MoodType.CALM -> R.drawable.calm_linear_emoji
                MoodType.HAPPY -> R.drawable.happy_linear_emoji
                MoodType.ANGRY -> R.drawable.angry_linear_emoji
                MoodType.ANXIOUS -> R.drawable.anxious_linear_emoji
                else -> -1
            }

            binding.ivEmojiSad.setImageResource(emojiRes)

            // User-friendly mood name
            binding.tvMoodType.text = when(mood.moodType) {
                MoodType.SAD -> "Sad"
                MoodType.CALM -> "Calm"
                MoodType.HAPPY -> "Happy"
                MoodType.ANGRY -> "Angry"
                MoodType.ANXIOUS -> "Anxious"
                else -> (-1).toString()
            }

            // Only date
            val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
            binding.tvDateTime.text = dateFormat.format(mood.moodDate)

//            binding.ivMenuIcon.setOnClickListener { view ->
//                val popup = android.widget.PopupMenu(view.context, view)
//                popup.menuInflater.inflate(R.menu.menu_item_options, popup.menu)
//                popup.setOnMenuItemClickListener { menuItem ->
//                    when(menuItem.itemId) {
////                        R.id.action_delete -> {
////                            // Call a callback to edit the item
////                            editListener?.invoke(mood)
////                            true
////                        }
//                        R.id.action_delete -> {
//                            // Call a callback to delete the item
//                            deleteListener?.invoke(mood)
//                            true
//                        }
//                        else -> false
//                    }
//                }
//                popup.show()
//            }


            binding.ivMenuIcon.setOnClickListener { view ->
                val popup = android.widget.PopupMenu(view.context, view)
                popup.menuInflater.inflate(R.menu.menu_item_options, popup.menu)

                // Set smaller width
                try {
                    val fields = popup.javaClass.declaredFields
                    for (field in fields) {
                        if (field.name == "mPopup") {
                            field.isAccessible = true
                            val menuPopupHelper = field.get(popup)
                            val popupWindow = menuPopupHelper.javaClass.getMethod("getPopup").invoke(menuPopupHelper) as android.widget.ListPopupWindow
                            popupWindow.width = 80 // Width in pixels, adjust as needed
                            break
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                popup.setOnMenuItemClickListener { menuItem ->
                    when(menuItem.itemId) {
                        R.id.action_delete -> {
                            deleteListener?.invoke(mood)
                            true
                        }
                        else -> false
                    }
                }

                popup.show()
            }

        }
    }

    fun setData(data: List<MoodTracker>) {
        moodList = data
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MoodViewHolder {
        val binding = ListOfMoodBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return MoodViewHolder(binding)
    }

    override fun getItemCount(): Int = moodList.size

    override fun onBindViewHolder(holder: MoodViewHolder, position: Int) {
        holder.bind(moodList[position])
    }

    fun setOnDeleteListener(listener: (MoodTracker) -> Unit) {
        deleteListener = listener
    }

    fun setOnEditListener(listener: (MoodTracker) -> Unit) {
        editListener = listener
    }
}
