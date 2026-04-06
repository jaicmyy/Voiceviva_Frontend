package com.simats.voice_viva

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.simats.voice_viva.network.models.ReportResponse

class ReportAdapter(
    private var reports: List<ReportResponse>,
    private val onViewClick: (ReportResponse) -> Unit,
    private val onDownloadClick: (ReportResponse) -> Unit
) : RecyclerView.Adapter<ReportAdapter.ReportViewHolder>() {

    class ReportViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvReg: TextView = itemView.findViewById(R.id.tv_report_reg)
        val tvSubject: TextView = itemView.findViewById(R.id.tv_report_subject)
        val tvScore: TextView = itemView.findViewById(R.id.tv_report_score)
        val tvDate: TextView = itemView.findViewById(R.id.tv_report_date)
        val btnView: Button = itemView.findViewById(R.id.btn_view_report)
        val btnDownload: Button = itemView.findViewById(R.id.btn_download_row)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ReportViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_report_row, parent, false)
        return ReportViewHolder(view)
    }

    override fun onBindViewHolder(holder: ReportViewHolder, position: Int) {
        val report = reports[position]
        holder.tvReg.text = report.registrationNumber
        holder.tvSubject.text = report.subjectName
        holder.tvScore.text = report.score.toInt().toString()
        // Format date to show only YYYY-MM-DD
        val createdDate = report.createdAt ?: "N/A"
        holder.tvDate.text = if (createdDate.contains(" ")) createdDate.split(" ")[0] else createdDate

        holder.btnView.setOnClickListener { onViewClick(report) }
        holder.btnDownload.setOnClickListener { onDownloadClick(report) }
    }

    override fun getItemCount(): Int = reports.size

    fun updateData(newReports: List<ReportResponse>) {
        reports = newReports
        notifyDataSetChanged()
    }
}
