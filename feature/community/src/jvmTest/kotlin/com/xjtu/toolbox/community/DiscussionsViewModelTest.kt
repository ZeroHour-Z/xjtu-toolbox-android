package com.xjtu.toolbox.community

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DiscussionsViewModelTest {
    @Test
    fun categoryRenameRestartsAuthorSearchWithoutReusingItsCursor() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = RenamingCategoryRepository()
        try {
            val viewModel = DiscussionsViewModel("fixture", "community", repository)
            try {
                runCurrent()
                viewModel.selectFilter("category")
                runCurrent()

                repository.categoryName = "新分类名"
                repository.requests.clear()
                viewModel.loadCategories()
                runCurrent()
                assertTrue(repository.requests.isEmpty(), "按 ID 查帖时，改名无需重拉列表")

                viewModel.selectAuthor("fixture")
                runCurrent()
                assertEquals("新分类名-cursor", viewModel.state.value.nextCursor)

                repository.pauseSearch = true
                viewModel.load()
                runCurrent()
                repository.categoryName = "再次改名"
                repository.pauseSearch = false
                repository.requests.clear()
                viewModel.loadCategories()
                runCurrent()
                assertTrue(repository.cancelledSearch)
                assertEquals(listOf<Pair<String?, String?>>("再次改名" to null), repository.requests)
                assertEquals("再次改名-cursor", viewModel.state.value.nextCursor)

                viewModel.load(more = true)
                runCurrent()
                assertEquals<Pair<String?, String?>>("再次改名" to "再次改名-cursor", repository.requests.last())
            } finally {
                viewModel.viewModelScope.cancel()
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun multipleSectionsSearchByNamesAndCategoryNarrowsWithoutLosingThem() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = RenamingCategoryRepository().apply {
            extra = (DiscussionSection.CHAT.categoryIds + DiscussionSection.FEEDBACK.categoryIds)
                .zip(listOf("校园闲聊", "功能建议", "求助与反馈")) { id, name -> GithubDiscussionCategory(id, name, false, slug = name) }
        }
        val ideas = DiscussionSection.FEEDBACK.categoryIds.first()
        val viewModel = DiscussionsViewModel("fixture", "community", repository)
        try {
            runCurrent()
            val picked = setOf(DiscussionSection.CHAT, DiscussionSection.FEEDBACK)
            viewModel.selectSections(picked)
            runCurrent()
            assertEquals(listOf("校园闲聊", "功能建议", "求助与反馈"), repository.queries.last().categoryNames)

            viewModel.selectFilter(ideas)
            runCurrent()
            assertEquals(DiscussionQuery(categoryId = ideas), repository.queries.last())
            assertEquals(picked, viewModel.state.value.sections)

            viewModel.selectFilter(null)
            runCurrent()
            assertEquals(3, repository.queries.last().categoryNames.size)

            viewModel.selectSections(emptySet())
            runCurrent()
            assertEquals(DiscussionQuery(), repository.queries.last())

            val loaded = repository.queries.size
            viewModel.selectSections(picked + DiscussionSection.OTHER)
            runCurrent()
            assertEquals(loaded, repository.queries.size, "勾满所有分区等于全部，不重新加载")
            viewModel.selectSections(emptySet())

            viewModel.selectFilter(ideas)
            runCurrent()
            assertEquals(setOf(DiscussionSection.FEEDBACK), viewModel.state.value.sections)
        } finally {
            viewModel.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class RenamingCategoryRepository : GithubDiscussionsRepository by GraphQlGithubDiscussionsRepository(
        token = { null },
        transport = GithubHttpTransport { _, _, _ -> error("Unexpected network request") },
    ) {
        var categoryName = "原分类名"
        var pauseSearch = false
        var cancelledSearch = false
        val requests = mutableListOf<Pair<String?, String?>>()
        val queries = mutableListOf<DiscussionQuery>()
        var extra = emptyList<GithubDiscussionCategory>()

        override suspend fun categories(owner: String, name: String) =
            Result.success(listOf(GithubDiscussionCategory("category", categoryName, false)) + extra)

        override suspend fun list(owner: String, name: String, cursor: String?, query: DiscussionQuery): Result<GithubDiscussionPage> {
            val searched = query.categoryNames.singleOrNull()
            queries += query
            requests += searched to cursor
            if (pauseSearch) {
                try {
                    awaitCancellation()
                } finally {
                    cancelledSearch = true
                }
            }
            val next = searched?.takeIf { cursor == null }?.let { "$it-cursor" }
            return Result.success(GithubDiscussionPage("repo", emptyList(), next))
        }
    }
}
