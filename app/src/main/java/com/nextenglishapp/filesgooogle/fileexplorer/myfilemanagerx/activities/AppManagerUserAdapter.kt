package com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.activities

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RadioButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.nextenglishapp.filesgooogle.fileexplorer.myfilemanagerx.R

class AppManagerUserAdapter(private val apps: List<AppInfo>) : RecyclerView.Adapter<AppManagerUserAdapter.ViewHolder>() {

    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.iv_app_icon)
        val tvName: TextView = view.findViewById(R.id.tv_app_name)
        val tvSize: TextView = view.findViewById(R.id.tv_size)
        val tvDates: TextView = view.findViewById(R.id.tv_dates)
        val rbSelect: RadioButton = view.findViewById(R.id.rb_select)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.list_item_app_manager, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps[position]
        holder.ivIcon.setImageDrawable(app.icon)
        holder.tvName.text = app.name
        holder.tvSize.text = app.size
        holder.tvDates.text = "Install : ${app.installDate}   ...date : ${app.updateDate}"
        holder.rbSelect.isChecked = app.isSelected

        holder.rbSelect.setOnClickListener {
            app.isSelected = !app.isSelected
            holder.rbSelect.isChecked = app.isSelected
        }

        holder.itemView.setOnClickListener {
            val intent = android.content.Intent(holder.itemView.context, AppDetailsActivity::class.java).apply {
                putExtra("package_name", app.packageName)
            }
            holder.itemView.context.startActivity(intent)
        }
    }

    override fun getItemCount(): Int = apps.size
}

