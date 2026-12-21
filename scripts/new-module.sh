#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C

name=${1:-}
if [[ $# != 1 || ! "$name" =~ ^[a-z][a-z0-9]*(_[a-z][a-z0-9]*)*$ ]]; then
    echo 'Usage: just new-module <lower_snake_case_name>' >&2
    exit 1
fi
case "$name" in
    as|break|class|continue|do|else|false|for|fun|if|in|interface|is|null|object|package|return|super|this|throw|true|try|typealias|typeof|val|var|when|while)
        echo "Choose a capability name other than the Kotlin keyword '$name'." >&2
        exit 1
        ;;
esac

cd "$(dirname "$0")/.."
type_name=$(awk -F _ '{ for (i = 1; i <= NF; i++) printf "%s%s", toupper(substr($i, 1, 1)), substr($i, 2) }' <<< "$name")
route_name=$(awk '{ print tolower(substr($0, 1, 1)) substr($0, 2) }' <<< "$type_name")
server="server/modules/$name"
android="android/modules/$name"
web="web/src/modules/$name"

mkdir -p .gradle
lock=.gradle/new-module.lock
if ! mkdir "$lock"; then
    echo 'Cannot acquire the module scaffold lock.' >&2
    exit 1
fi
server_created=false
android_created=false
web_created=false
cleanup() {
    local status=$?
    if (( status != 0 )); then
        if "$web_created"; then rm -rf -- "$web"; fi
        if "$android_created"; then rm -rf -- "$android"; fi
        if "$server_created"; then rm -rf -- "$server"; fi
    fi
    rm -f -- "$lock/settings.gradle.kts"
    rmdir -- "$lock"
}
trap cleanup EXIT
trap 'exit 130' INT
trap 'exit 143' TERM

for path in "$server" "$android" "$web"; do
    if [[ -e "$path" || -L "$path" ]]; then
        echo "Already exists: $path" >&2
        exit 1
    fi
done
if grep -Fq -- ":modules:$name\"" settings.gradle.kts; then
    echo "Capability '$name' is already included in settings.gradle.kts." >&2
    exit 1
fi

mkdir -p server/modules android/modules web/src/modules
mkdir -- "$server"
server_created=true
mkdir -- "$android"
android_created=true
mkdir -- "$web"
web_created=true

server_source="$server/src/main/kotlin/dev/pkolosinski/gyst/server/modules/$name"
android_source="$android/src/main/kotlin/dev/pkolosinski/gyst/android/modules/$name"
mkdir -p "$server_source" "$android_source"

cat > "$server/build.gradle.kts" <<'EOF'
plugins {
    id("gyst.kotlin-jvm")
}

dependencies {
    implementation(project(":shared:contract"))
    implementation(project(":server:db"))
    implementation(libs.ktor.server.core)
}
EOF
cat > "$server_source/${type_name}Module.kt" <<EOF
package dev.pkolosinski.gyst.server.modules.$name

import io.ktor.server.routing.Route
import org.jooq.DSLContext

fun Route.${route_name}Module(db: DSLContext) {
}
EOF

cat > "$android/build.gradle.kts" <<EOF
plugins {
    id("com.android.library")
    alias(libs.plugins.kotlin.compose)
    id("org.jlleitschuh.gradle.ktlint")
}

kotlin {
    jvmToolchain(25)
}

android {
    namespace = "dev.pkolosinski.gyst.android.modules.$name"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
}
EOF
cat > "$android_source/${type_name}Screen.kt" <<EOF
package dev.pkolosinski.gyst.android.modules.$name

import androidx.compose.runtime.Composable

@Composable
fun ${type_name}Screen() {
}
EOF

cat > "$web/${type_name}Section.tsx" <<EOF
export function ${type_name}Section() {
  return null
}
EOF
printf "export { %sSection } from './%sSection'\n" "$type_name" "$type_name" > "$web/index.ts"

cp -p settings.gradle.kts "$lock/settings.gradle.kts"
printf 'include(":server:modules:%s")\ninclude(":android:modules:%s")\n' "$name" "$name" >> "$lock/settings.gradle.kts"
mv -- "$lock/settings.gradle.kts" settings.gradle.kts
trap 'rm -f -- "$lock/settings.gradle.kts"; rmdir -- "$lock"' EXIT
printf 'Scaffolded %s, %s, and %s\n' "$server" "$android" "$web"
