package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "jobs")
data class JobEntity(
    @PrimaryKey val id: String,
    val title: String,
    val company: String,
    val location: String,
    val datePosted: String,
    val applyUrl: String,
    val description: String,
    val isTracked: Boolean = false,
    val matchScore: Int = -1,
    val matchedSkillsJson: String = "[]",
    val missingSkillsJson: String = "[]",
    val optimizedResume: String = "",
    val optimizedCoverLetter: String = "",
    val status: String = "Discovered", // "Discovered", "Applying", "Applied"
    val timestamp: Long = System.currentTimeMillis()
) : Serializable
