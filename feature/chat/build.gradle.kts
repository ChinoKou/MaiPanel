plugins {
    id("maipanel.android.feature")
}

// 聊天骨架不发起网络请求，也不引用会话与网络类型；架构测试检查这两点（docs/ARCHITECTURE.md §10.2）。
