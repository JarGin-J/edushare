package com.edushare.core.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * 图片签名自动换签拦截器。
 *
 *  COS 私有桶返回的图片 URL 带 1 小时有效期签名，过期后 COS 返回 403。
 *  本拦截器挂在 Coil 全局 ImageLoader 的 OkHttpClient 上：
 *  图片请求遇到 403 且 URL 是 COS 签名地址时，同步调用后端 storage/resign 用旧 URL 换新签名 URL，再用新 URL 重试一次。
 *  7 处 AsyncImage 无需改动，数据库中已保存的旧签名 URL 也能自愈。
 *
 *  换签请求通过 EduShareApi（AppModule 提供的 Retrofit，已挂 AuthInterceptor）发出，
 *  与图片加载用的 OkHttpClient 不同，不会发生递归。
 */
class ResignUrlInterceptor(private val api: EduShareApi) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val oldUrl = request.url.toString()

        // 仅对 COS 签名地址且 403 时尝试换签；其它响应原样返回。
        if (response.code != 403 || !isCosSignedUrl(oldUrl)) return response

        val newUrl = try {
            val result = api.resignStorageUrlCall(oldUrl).execute()
            if (result.isSuccessful && result.body()?.isSuccess == true) result.body()?.data else null
        } catch (e: Exception) {
            null
        } ?: try {
            // 匿名分享页/未登录启动时无可用 JWT，改用公开素材匿名重签接口
            val result = api.publicResignStorageUrlCall(oldUrl).execute()
            if (result.isSuccessful && result.body()?.isSuccess == true) result.body()?.data else null
        } catch (e: Exception) {
            null
        }

        // 换签失败或新 URL 相同：原样返回 403，交给 Coil 显示错误占位。
        if (newUrl.isNullOrBlank() || newUrl == oldUrl) return response

        // 换签成功：关闭旧响应释放连接，用新 URL 重试一次。
        response.close()
        val newRequest = request.newBuilder().url(newUrl).build()
        return chain.proceed(newRequest)
    }

    private fun isCosSignedUrl(url: String): Boolean =
        url.contains("q-sign-algorithm", ignoreCase = true) ||
            url.contains("myqcloud.com", ignoreCase = true)
}
