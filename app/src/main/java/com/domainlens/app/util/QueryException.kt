package com.domainlens.app.util

import com.domainlens.app.model.QueryIssue

/**
 * 携带结构化失败原因的异常，便于上层按 code 决定重试、降级还是直接展示。
 */
class QueryException(val issue: QueryIssue) : Exception(issue.message)