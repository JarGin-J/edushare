package com.edushare.core.network

/** 全局 SSE 客户端引用：挤下线确定退出时立即停止重连，避免退出后继续收到推送。 */
object NotificationStreamClientHolder {
    @Volatile private var client: NotificationStreamClient? = null

    fun bind(client: NotificationStreamClient) {
        this.client = client
    }

    fun stop() {
        client?.stop()
        client = null
    }
}
