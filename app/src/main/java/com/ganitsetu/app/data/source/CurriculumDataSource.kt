package com.ganitsetu.app.data.source

import com.ganitsetu.app.data.model.CoursePack

interface CurriculumDataSource {
    suspend fun loadCoursePacks(): List<CoursePack>
}
