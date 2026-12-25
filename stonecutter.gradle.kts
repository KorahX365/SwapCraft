plugins {
    id("dev.kikugie.stonecutter")
    alias(libs.plugins.kotlin.jvm) apply false
}

stonecutter active "26.4.1-fabric"

stonecutter parameters {
    val (version, loader) = current.project.split('-', limit = 2)
    properties {
        tags(version, loader)
    }
    constants {
        match(loader, "fabric")
    }
    replacements {
        string(current.parsed >= "1.21.11") {
            replace("ResourceLocation", "Identifier")
        }
        string(current.parsed >= "26.1") {
            replace("GuiGraphics", "GuiGraphicsExtractor")
            replace("guiGraphics.drawCenteredString(", "guiGraphics.centeredText(")
            replace("guiGraphics.drawString(", "guiGraphics.text(")
            replace("g.drawString(", "g.text(")
            replace("guiGraphics.renderOutline(", "guiGraphics.outline(")
            replace("g.renderOutline(", "g.outline(")
            replace("PayloadTypeRegistry.playS2C()", "PayloadTypeRegistry.clientboundPlay()")
            replace("PayloadTypeRegistry.playC2S()", "PayloadTypeRegistry.serverboundPlay()")
        }
    }
}
