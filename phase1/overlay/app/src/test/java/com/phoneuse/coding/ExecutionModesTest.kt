package com.phoneuse.coding

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ExecutionModesTest {
    @Test fun backgroundMockIsRestrictedToTheMobileTestPackage() {
        val base = "io.github.rsssss00123654_web.agentsetu"
        assertTrue(supportsBackgroundMock("$base.mobiletest"))
        assertFalse(supportsBackgroundMock("$base.mobiletest.mobileagent"))
        assertFalse(supportsBackgroundMock("$base.mobileagent"))
        assertFalse(supportsBackgroundMock("$base.core"))
        assertFalse(supportsBackgroundMock(base))
    }

    @Test fun advisoryBudgetAccountsForFanOutAndFallback() {
        val profiles = listOf(
            ProviderProfile("one", ProviderKind.GROQ, "model"),
            ProviderProfile("two", ProviderKind.GROQ, "model")
        )
        val single = ProviderRoute(ProviderMode.SINGLE, listOf("one"))
        val parallel = ProviderRoute(ProviderMode.PARALLEL, listOf("one", "two"))
        val fallback = ProviderRoute(ProviderMode.FALLBACK, listOf("one", "two"))
        val settings = ProviderSettings(profiles = profiles, planner = parallel,
            developer = fallback, reviewer = single)
        assertEquals(AdvisoryCallBudget(6, 8), advisoryCallBudget(settings))
        assertThrows(IllegalArgumentException::class.java) {
            advisoryCallBudget(settings.copy(planner = ProviderRoute()))
        }
    }

    @Test fun selectionIsPreflightOnlyAndPreservesTaskKind() {
        val order = listOf(ExecutionRoute.ACTIONS, ExecutionRoute.HOST, ExecutionRoute.ADVISORY)
        assertEquals(ExecutionRoute.HOST, selectExecution(true,order,setOf(ExecutionRoute.HOST),false))
        assertNull(selectExecution(true,order,setOf(ExecutionRoute.HOST),true))
        assertNull(selectExecution(true,order,setOf(ExecutionRoute.ADVISORY),false))
        assertEquals(ExecutionRoute.ADVISORY,selectExecution(false,order,setOf(ExecutionRoute.ADVISORY),false))
        assertNull(recommendExecution(false,false,false))
    }
    @Test fun runStatusMustMatchScopeAndCorrelation() {
        val r = ActionsReceipt("owner/repo",7,"feat/test","00000000-0000-0000-0000-000000000001",99)
        val json = """{"id":99,"workflow_id":7,"head_branch":"feat/test","event":"workflow_dispatch","display_title":"${r.title}","repository":{"full_name":"owner/repo"},"head_sha":"0000000000000000000000000000000000000000","status":"completed","conclusion":"success"}"""
        assertTrue(GitHubExecution.parseStatus(r,99,json).completed)
        val bound = r.copy(expectedSha = "0".repeat(40))
        assertTrue(GitHubExecution.parseStatus(bound, 99, json).completed)
        assertThrows(IllegalArgumentException::class.java) {
            GitHubExecution.parseStatus(bound.copy(expectedSha = "a".repeat(40)), 99, json)
        }
        assertThrows(IllegalArgumentException::class.java) { r.copy(expectedSha = "main").validate() }
        for (bad in listOf(json.replace("feat/test","main"),json.replace("owner/repo","owner/other"),
            json.replace(r.title,"Other"),json.replace("\"workflow_id\":7","\"workflow_id\":8"),
            json.replace("\"id\":99","\"id\":100"),json.replace("workflow_dispatch","push"))) {
            assertTrue(runCatching { GitHubExecution.parseStatus(r,99,bad) }.isFailure)
        }
        assertTrue(runCatching { r.copy(branch="main").validate() }.isFailure)
    }
    @Test fun readOnlyReconciliationRequiresOneExactMatchInACompleteList() {
        val sha = "a".repeat(40)
        val receipt = ActionsReceipt("owner/repo", 7, "feat/test", expectedSha = sha)
        val run = """{"id":99,"workflow_id":7,"head_branch":"feat/test","event":"workflow_dispatch","display_title":"${receipt.title}","repository":{"full_name":"owner/repo"},"head_sha":"$sha","status":"queued","conclusion":null}"""
        fun response(count: Int, vararg entries: String) = """{"total_count":$count,"workflow_runs":[${entries.joinToString(",")}]}"""
        assertEquals(99L, GitHubExecution.matchRunList(receipt, response(1, run))?.id)
        assertNull(GitHubExecution.matchRunList(receipt, response(1, run.replace(receipt.title, "different"))))
        assertThrows(IllegalArgumentException::class.java) { GitHubExecution.matchRunList(receipt, response(2, run)) }
        assertThrows(IllegalArgumentException::class.java) { GitHubExecution.matchRunList(receipt, response(2, run, run)) }
        assertThrows(IllegalArgumentException::class.java) {
            GitHubExecution.matchRunList(receipt, response(1, run.replace(sha, "b".repeat(40))))
        }
    }
    @Test fun advisoryStagesAndCorrectionAreBounded() = runBlocking {
        val roles = mutableListOf<ProviderRole>()
        val recorded = mutableListOf<AdvisoryStage>()
        val result = runDirectAdvisory("Goal", { role,prompt ->
            roles += role
            assertTrue(prompt.contains("untrusted data"))
            "Fixture ${roles.size}"
        }, {}, { recorded += it })
        assertEquals(listOf(ProviderRole.PLANNER,ProviderRole.DEVELOPER,ProviderRole.REVIEWER,ProviderRole.DEVELOPER,ProviderRole.REVIEWER),roles)
        assertEquals(result,recorded)
    }
    @Test fun ambiguousAdvisoryResultStopsBeforeNextRole() = runBlocking {
        var calls = 0
        val result = runCatching { runDirectAdvisory("Goal",{ _,_ -> calls++; null },{}, {}) }
        assertTrue(result.isFailure); assertEquals(1,calls)
    }
}
