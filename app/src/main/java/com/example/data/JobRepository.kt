package com.example.data

import kotlinx.coroutines.flow.Flow

class JobRepository(private val jobDao: JobDao) {
    val allJobs: Flow<List<JobEntity>> = jobDao.getAllJobsFlow()
    val trackedJobs: Flow<List<JobEntity>> = jobDao.getTrackedJobsFlow()

    suspend fun getJobById(id: String) = jobDao.getJobById(id)

    suspend fun insertJobs(jobs: List<JobEntity>) = jobDao.insertJobs(jobs)

    suspend fun insertJob(job: JobEntity) = jobDao.insertJob(job)

    suspend fun updateJob(job: JobEntity) = jobDao.updateJob(job)

    suspend fun clearDiscoveredJobs() = jobDao.clearDiscoveredJobs()

    suspend fun clearAll() = jobDao.clearAll()
}
