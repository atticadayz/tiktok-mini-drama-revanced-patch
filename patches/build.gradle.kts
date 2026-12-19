group = "local.tiktokminis"
version = (findProperty("patchesVersion") as String?) ?: "0.1.0"

patches {
    about {
        name = "TikTok Mini Drama Patches"
        description = "ReVanced patches for TikTok Mini Drama"
        source = "https://github.com/atticadayz/tiktok-mini-drama-revanced-patch"
        author = "atticadayz"
        contact = ""
        website = "https://github.com/atticadayz/tiktok-mini-drama-revanced-patch"
        license = "GNU General Public License v3.0"
    }
}

 
// Catch syntax/serialization problems in our injected DEX before publishing.
val verifyDramaHelpers by tasks.registering(JavaExec::class) {
    dependsOn(tasks.named("classes"))
    val mainSources = project.extensions.getByType<org.gradle.api.tasks.SourceSetContainer>().getByName("main")
    classpath = mainSources.runtimeClasspath
    mainClass.set("app.revanced.patches.tiktok.minis.DramaApiLanguagePreferencePatchKt")
}
tasks.matching { it.name == "buildAndroid" }.configureEach {
    dependsOn(verifyDramaHelpers)
}
