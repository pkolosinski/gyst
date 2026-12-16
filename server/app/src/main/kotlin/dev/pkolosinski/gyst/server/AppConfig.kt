package dev.pkolosinski.gyst.server

data class AppConfig(
    val serverPort: Int,
    val dbHost: String,
    val dbPort: Int,
    val dbName: String,
    val dbUser: String,
    val dbPassword: String,
) {
    val dbUrl: String get() = "jdbc:postgresql://$dbHost:$dbPort/$dbName"

    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()) = AppConfig(
            serverPort = env["GYST_SERVER_PORT"]?.toInt() ?: 8081,
            dbHost = env["GYST_PG_HOST"] ?: "localhost",
            dbPort = env["GYST_PG_PORT"]?.toInt() ?: 5432,
            dbName = env["GYST_PG_DB"] ?: "gyst",
            dbUser = env["GYST_PG_USER"] ?: "gyst",
            dbPassword = env["GYST_PG_PASSWORD"] ?: "gyst",
        )
    }
}
