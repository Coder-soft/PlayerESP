Technical Architecture & Rendering Research
To build a lightweight, undetectable client-side ESP, you must understand how Minecraft processes outlines:

The Shader Pipeline: When rendering entities, the game engine checks if an entity should display an outline. If true, the entity's model geometry is rendered to an independent framebuffer target (entityOutlineTarget).

The Compositing Pass: Minecraft applies a post-processing blur shader (entity_outline.json) over this frame buffer. It ignores depth-testing relative to standard block coordinates, rendering a clean silhouette outline directly over your screen context—meaning players become visible through walls.

The Hook: Instead of heavy, custom OpenGL/LWJGL rendering loops that can tank your frame rate, you can intercept Entity.isGlowing() via a Fabric Mixin. Forcing this to evaluate to true on the client thread tricks the engine into routing nearby players directly through the vanilla outline shader.

Step-by-Step Implementation Plan
1. Project Configuration (build.gradle)
   Ensure your environment is set up for Minecraft 1.21.11 and targets the official Mojang mappings natively.

Groovy
plugins {
id 'fabric-loom' version '1.7-SNAPSHOT'
}

dependencies {
minecraft "com.mojang:minecraft:1.21.11"
mappings minecraft.officialMojangMappings()

    modImplementation "net.fabricmc:fabric-loader:${project.loader_version}"
    modImplementation "net.fabricmc.fabric-api:fabric-api:${project.fabric_version}"
}
2. Mod Manifest Configuration (fabric.mod.json)
   Because this modification reads and executes changes strictly on the rendering loop, it belongs explicitly in the client entrypoint block.

JSON
{
"schemaVersion": 1,
"id": "player_esp",
"version": "1.0.0",
"name": "Player ESP",
"environment": "client",
"entrypoints": {
"client": [
"com.example.esp.EspMod"
]
},
"mixins": [
"player_esp.mixins.json"
],
"depends": {
"fabricloader": ">=0.19.2",
"minecraft": "1.21.11",
"fabric-api": "*"
}
}
3. The Client Entrypoint & Toggle Mechanism (EspMod.java)
   This class initializes a toggle keybinding (defaulting to the 'Y' key) and provides a safe global flag to check whether your ESP feature is active.

Java
package com.example.esp;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class EspMod implements ClientModInitializer {
private static boolean espEnabled = false;
private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        // Register keybinding in the Controls menu
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.playeresp.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_Y,
                "category.playeresp"
        ));

        // Polling loop for input state changes
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) {
                espEnabled = !espEnabled;
                if (client.player != null) {
                    // Send an action-bar notification to the player
                    client.player.displayClientMessage(
                        Component.literal("§7[§cESP§7] §fPlayer ESP: " + (espEnabled ? "§aENABLED" : "§cDISABLED")), 
                        true
                    );
                }
            }
        });
    }

    public static boolean isEspEnabled() {
        return espEnabled;
    }
}
4. Injecting into the Render Chain (PlayerMixin.java)
   This is the core engine of your ESP. By injecting at the HEAD of isGlowing(), you short-circuit vanilla logic for other player entities.

Additionally, you can override getTeamColor() to force a custom ESP color scheme (e.g., bright red or aqua) rather than relying on vanilla's default team colors.

Java
package com.example.esp.mixin;

import com.example.esp.EspMod;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {

    @Inject(method = "isGlowing", at = @At("HEAD"), cancellable = true)
    private void makePlayersGlow(CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;
        
        // Ensure calculations happen exclusively on the logical client rendering thread
        if (player.level().isClientSide()) {
            Player localPlayer = Minecraft.getInstance().player;
            
            // Render outline for all loaded player entities except yourself
            if (localPlayer != null && player != localPlayer) {
                if (EspMod.isEspEnabled()) {
                    cir.setReturnValue(true);
                }
            }
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void setCustomEspColor(CallbackInfoReturnable<Integer> cir) {
        Player player = (Player) (Object) this;
        
        if (player.level().isClientSide() && EspMod.isEspEnabled()) {
            Player localPlayer = Minecraft.getInstance().player;
            if (localPlayer != null && player != localPlayer) {
                // Returns an integer RGB color code (e.g., 0xFF0000 is Bright Red)
                cir.setReturnValue(0xFF0000); 
            }
        }
    }
}
Multiplayer Safety & Anti-Cheat Analysis
Because this approach is entirely visual, its safety profile differs from typical intrusive cheats:

Server-Side Invisibility: If an anti-cheat uses an asynchronous entity hider (removing player data entirely from packets when they are blocked by walls), the client memory will not contain the player's position. In those specific scenarios, your ESP will only highlight them the split second they step past a wall and their data packets resume syncing.

Packet Hygiene: This design reads values natively and alters no out-bound data packets (Serverbound...). You are entirely immune to server-side checks that monitor malformed movement packets or rapid state updates.

Screenshots: Because the vanilla shader draws directly into the framebuffer, these outlines will appear on manual screenshots taken in-game. Keep this in mind if playing on moderated servers that request client verification.

Documentation & Developer Resources
To deepen your research on modern Fabric systems or troubleshoot rendering pipelines, consult these core targets:

Fabric Documentation: Check out the Fabric Wiki Tutorial on Mixins for clear debugging and class export tips.

Official Mappings Migration: Read the updates on the Fabric 1.21.11 Lifecycle Blog to understand the transition mechanics away from Yarn.