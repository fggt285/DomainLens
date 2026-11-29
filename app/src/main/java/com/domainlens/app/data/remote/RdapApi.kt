package com.domainlens.app.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Url

/**
 * RDAP 接口。RDAP 响应结构差异较大（vcardArray、嵌套 entities），
 * 因此这里先拿原始 JSON 文本，再由 RdapClient 手工解析，避免强类型模型对字段过度假设。
 */
interface RdapApi {
    @GET
    suspend fun get(@Url url: String): Response<ResponseBody>
}