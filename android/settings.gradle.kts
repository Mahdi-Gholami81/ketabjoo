// روی CI (GitHub Actions) مخازن اصلی سریع‌ترند؛ محلی: میرورها اول
// (متغیر onCi باید داخل هر بلوک جدا تعریف شود — بلوک‌های settings مقدارهای بیرونی را نمی‌بینند)

pluginManagement {
    val onCi = System.getenv("CI") == "true"
    repositories {
        if (!onCi) {
            maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
            maven("https://mirrors.huaweicloud.com/repository/maven/")
        }
        mavenCentral()
        google()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    val onCi = System.getenv("CI") == "true"
    repositories {
        if (!onCi) {
            maven("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
            maven("https://mirrors.huaweicloud.com/repository/maven/")
        }
        mavenCentral()
        google()
    }
}

rootProject.name = "Ketabjoo"
include(":app")
