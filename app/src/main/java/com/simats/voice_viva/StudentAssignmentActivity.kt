package com.simats.voice_viva

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import com.simats.voice_viva.network.RetrofitClient
import android.view.View
import android.widget.AdapterView
import com.simats.voice_viva.network.models.StudentAssignment
import com.simats.voice_viva.network.models.Subject
import com.simats.voice_viva.network.models.AssignStudentRequest

class StudentAssignmentActivity : AppCompatActivity() {

    private val assignments = mutableListOf<StudentAssignment>()
    private val allSubjects = mutableListOf<Subject>() 
    private var subjectsList = ArrayList<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_student_assignment)

        subjectsList = intent.getStringArrayListExtra("subjects") ?: arrayListOf()

        val spinnerFilterSub = findViewById<Spinner>(R.id.spinner_filter_subject)
        val spinnerFilterStu = findViewById<Spinner>(R.id.spinner_filter_student)
        val spinnerAssignSub = findViewById<Spinner>(R.id.spinner_assign_subject)
        
        val etReg = findViewById<EditText>(R.id.et_reg_number)
        val btnAssign = findViewById<Button>(R.id.btn_assign)

        // Setup Spinners
        val subjectOptions = mutableListOf("All Subjects")
        val subAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, subjectOptions)
        subAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerFilterSub.adapter = subAdapter
        spinnerAssignSub.adapter = subAdapter

        val stuOptions = mutableListOf("All Students")
        val stuAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, stuOptions)
        stuAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerFilterStu.adapter = stuAdapter

        setupFilters()
        fetchSubjects(subjectOptions, subAdapter)
        fetchAssignments(stuOptions, stuAdapter)

        btnAssign.setOnClickListener {
            val reg = etReg.text.toString().trim()
            val subName = spinnerAssignSub.selectedItem?.toString() ?: ""

            val selectedSubject = allSubjects.find { it.name == subName }

            if (reg.isEmpty() || selectedSubject == null || subName == "All Subjects") {
                Toast.makeText(this, "Please enter Reg No and select a valid Subject", Toast.LENGTH_SHORT).show()
            } else {
                val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
                var password = "STU"
                for (i in 0 until 8) {
                    password += chars[(0 until chars.length).random()]
                }
                
                val req = AssignStudentRequest(reg, selectedSubject.id, password)
                RetrofitClient.getService(this).assignStudent(req).enqueue(object : Callback<Void> {
                    override fun onResponse(call: Call<Void>, response: Response<Void>) {
                        if (response.isSuccessful) {
                            Toast.makeText(this@StudentAssignmentActivity, "Student Assigned!", Toast.LENGTH_SHORT).show()
                            fetchAssignments(stuOptions, stuAdapter)
                            etReg.text.clear()
                        } else {
                            val errorBody = response.errorBody()?.string() ?: "Unknown error"
                            Toast.makeText(this@StudentAssignmentActivity, "Failed: $errorBody", Toast.LENGTH_LONG).show()
                        }
                    }
                    override fun onFailure(call: Call<Void>, t: Throwable) {
                         Toast.makeText(this@StudentAssignmentActivity, "Error: ${t.message}", Toast.LENGTH_SHORT).show()
                    }
                })
            }
        }

        findViewById<ImageView>(R.id.btn_back_to_dash).setOnClickListener { finish() }

        // Bottom Navigation Logic
        findViewById<LinearLayout>(R.id.bottom_nav_subjects)?.setOnClickListener {
            val intent = Intent(this, DashboardActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_config)?.setOnClickListener {
            val intent = Intent(this, VivaConfigurationActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }

        findViewById<LinearLayout>(R.id.bottom_nav_reports)?.setOnClickListener {
            val intent = Intent(this, ReportsActivity::class.java)
            intent.putStringArrayListExtra("subjects", subjectsList)
            val options = androidx.core.app.ActivityOptionsCompat.makeSceneTransitionAnimation(this, findViewById(R.id.bottom_nav), "shared_bottom_nav")
            startActivity(intent, options.toBundle())
            finish()
        }
    }

    private fun fetchSubjects(options: MutableList<String>, adapter: ArrayAdapter<String>) {
        RetrofitClient.getService(this).getSubjects().enqueue(object : Callback<List<Subject>> {
            override fun onResponse(call: Call<List<Subject>>, response: Response<List<Subject>>) {
                if (response.isSuccessful) {
                    allSubjects.clear()
                    response.body()?.let { 
                        allSubjects.addAll(it)
                        options.clear()
                        options.add("All Subjects")
                        options.addAll(it.map { s -> s.name }.sorted())
                        adapter.notifyDataSetChanged()
                    }
                }
            }
            override fun onFailure(call: Call<List<Subject>>, t: Throwable) {}
        })
    }

    private fun fetchAssignments(stuOptions: MutableList<String>, stuAdapter: ArrayAdapter<String>) {
        RetrofitClient.getService(this).getStudentAssignments().enqueue(object : Callback<List<StudentAssignment>> {
             override fun onResponse(call: Call<List<StudentAssignment>>, response: Response<List<StudentAssignment>>) {
                 if (response.isSuccessful) {
                     assignments.clear()
                     response.body()?.let {
                         assignments.addAll(it)
                         stuOptions.clear()
                         stuOptions.add("All Students")
                         stuOptions.addAll(assignments.map { a -> a.registrationNumber }.distinct().sorted())
                         stuAdapter.notifyDataSetChanged()
                     }
                     applyFilters()
                 }
             }
             override fun onFailure(call: Call<List<StudentAssignment>>, t: Throwable) {
                 Toast.makeText(this@StudentAssignmentActivity, "Failed to fetch assignments", Toast.LENGTH_SHORT).show()
             }
        })
    }

    private fun setupFilters() {
        val spinnerFilterSub = findViewById<Spinner>(R.id.spinner_filter_subject)
        val spinnerFilterStu = findViewById<Spinner>(R.id.spinner_filter_student)

        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                applyFilters()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        spinnerFilterSub.onItemSelectedListener = listener
        spinnerFilterStu.onItemSelectedListener = listener
    }

    private fun applyFilters() {
        val spinnerFilterSub = findViewById<Spinner>(R.id.spinner_filter_subject)
        val spinnerFilterStu = findViewById<Spinner>(R.id.spinner_filter_student)

        val selectedSub = spinnerFilterSub.selectedItem?.toString() ?: "All Subjects"
        val selectedStu = spinnerFilterStu.selectedItem?.toString() ?: "All Students"

        var filtered = assignments.toList()

        if (selectedSub != "All Subjects") {
            filtered = filtered.filter { it.subjectName == selectedSub }
        }

        if (selectedStu != "All Students") {
            filtered = filtered.filter { it.registrationNumber == selectedStu }
        }

        updateList(filtered)
    }

    private fun updateList(list: List<StudentAssignment>) {
        val container = findViewById<LinearLayout>(R.id.assigned_list_container)
        container.removeAllViews()

        list.reversed().forEach { assignment ->
            val row = LayoutInflater.from(this).inflate(R.layout.item_student_row, container, false)
            row.findViewById<TextView>(R.id.tv_stu_reg).text = assignment.registrationNumber
            row.findViewById<TextView>(R.id.tv_stu_pass).text = assignment.pass
            row.findViewById<TextView>(R.id.tv_stu_subject).text = assignment.subjectName
            container.addView(row)
        }
    }
}
