// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    // Firebase (đăng nhập) - đọc app/google-services.json
    id("com.google.gms.google-services") version "4.6.0" apply false
}