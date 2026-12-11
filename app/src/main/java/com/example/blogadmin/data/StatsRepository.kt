package com.example.blogadmin.data

import com.example.blogadmin.core.model.DashboardStats
import com.example.blogadmin.core.model.SiteInfo
import com.example.blogadmin.core.network.requireData

class StatsRepository(private val api: BlogApi) {

    suspend fun stats(): DashboardStats = api.stats().requireData()

    suspend fun site(): SiteInfo = api.site().requireData()
}
