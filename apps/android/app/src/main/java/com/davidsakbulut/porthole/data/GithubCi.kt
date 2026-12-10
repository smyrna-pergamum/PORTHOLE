package com.davidsakbulut.porthole.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/** Latest result of one GitHub Actions workflow. */
data class WorkflowStatus(
    val workflow: String,
    val file: String,
    val status: String, // queued | in_progress | completed
    val conclusion: String?, // success | failure | cancelled | ...
    val branch: String,
    val durationLabel: String,
) {
    val label: String
        get() = when {
            status != "completed" -> "RUN"
            conclusion == "success" -> "PASS"
            conclusion == "failure" -> "FAIL"
            else -> (conclusion ?: "?").uppercase().take(6)
        }
}

@Serializable
private data class RunsResponse(val workflow_runs: List<Run> = emptyList())

@Serializable
private data class Run(
    val name: String = "",
    val path: String = "",
    val status: String = "",
    val conclusion: String? = null,
    val head_branch: String = "",
    val run_started_at: String? = null,
    val updated_at: String? = null,
)

/** Reads public workflow runs; no token needed for public repositories. */
class GithubCi(private val repo: String = DEFAULT_REPO) {
    private val client = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): Result<List<WorkflowStatus>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/actions/runs?per_page=30")
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { res ->
                check(res.isSuccessful) { "GitHub API ${res.code}" }
                val body = res.body?.string().orEmpty()
                json.decodeFromString<RunsResponse>(body).workflow_runs
                    .distinctBy { it.path }
                    .map { it.toStatus() }
            }
        }
    }

    private fun Run.toStatus() = WorkflowStatus(
        workflow = name,
        file = path.substringAfterLast('/'),
        status = status,
        conclusion = conclusion,
        branch = head_branch,
        durationLabel = duration(run_started_at, updated_at),
    )

    private fun duration(start: String?, end: String?): String = runCatching {
        // java.time needs API 26; SimpleDateFormat works back to minSdk 23.
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val secs = (fmt.parse(end!!)!!.time - fmt.parse(start!!)!!.time) / 1000
        if (secs >= 60) "${secs / 60}m ${secs % 60}s" else "${secs}s"
    }.getOrDefault("—")

    companion object {
        const val DEFAULT_REPO = "smyrna-pergamum/PORTHOLE"
    }
}
