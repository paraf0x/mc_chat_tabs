package com.chattabs.mixin;

import com.chattabs.ChatFocusHelper;
import com.chattabs.ClientCommandRunner;
import com.chattabs.tab.SendCommandRouter;
import net.minecraft.client.Minecraft;
import com.chattabs.tab.TabManager;
import com.chattabs.ui.ChatBoxLayout;
import com.chattabs.ui.ChatLayoutMath;
import com.chattabs.ui.TabBar;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.platform.InputConstants;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin extends Screen {

    @Shadow
    protected EditBox input;

    @Shadow
    public abstract void moveInHistory(int dir);

    @Unique
    private TabBar tabBar;

    protected ChatScreenMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void onInit(CallbackInfo ci) {
        ChatFocusHelper.setChatField(this.input);

        tabBar = new TabBar(2, this.height - 40, this.width - 4);
        this.addRenderableWidget(tabBar);
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void onRemoved(CallbackInfo ci) {
        ChatFocusHelper.clearChatField();
    }

    @Inject(method = "mouseClicked", at = @At("RETURN"))
    private void onMouseClicked(CallbackInfoReturnable<Boolean> cir) {
        ChatFocusHelper.refocus();
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void onKeyPressed(KeyEvent input, CallbackInfoReturnable<Boolean> cir) {
        int key = input.key();

        if (key == InputConstants.KEY_TAB && input.hasControlDown()) {
            TabManager.getInstance().cycleActiveTab(input.hasShiftDown() ? -1 : 1);
            ChatFocusHelper.refocusImmediate();
            cir.setReturnValue(true);
            return;
        }

        if (key == InputConstants.KEY_UP) {
            moveInHistory(-1);
            ChatFocusHelper.refocusImmediate();
            cir.setReturnValue(true);
            return;
        }
        if (key == InputConstants.KEY_DOWN) {
            moveInHistory(1);
            ChatFocusHelper.refocusImmediate();
            cir.setReturnValue(true);
        }
    }

    // Chat text is drawn translated by the chat offset, but vanilla looks up clicked links at the
    // untranslated spot. Moving the lookup point by the same offset makes links clickable where they appear.
    @WrapOperation(method = "mouseClicked", at = @At(value = "NEW",
            target = "(Lnet/minecraft/client/gui/Font;II)Lnet/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder;"))
    private ActiveTextCollector.ClickableStyleFinder chattabs$shiftClickLookup(Font font, int x, int y,
            Operation<ActiveTextCollector.ClickableStyleFinder> original) {
        ChatBoxLayout.Offset offset = ChatLayoutMath.currentChatOffset(this.width, this.height);
        return original.call(font, x - offset.x(), y - offset.y());
    }

    @Inject(method = "moveInHistory", at = @At("TAIL"))
    private void onMoveInHistory(int offset, CallbackInfo ci) {
        ChatFocusHelper.refocusImmediate();
    }

    @Inject(method = "handleChatInput", at = @At("HEAD"))
    private void noteOutgoingCommand(String message, boolean addToRecent, CallbackInfo ci) {
        if (message.startsWith("/")) {
            TabManager.getInstance().noteOutgoingCommand(message);
        }
    }

    // Turn the line into a DM here, after it went into chat history unprefixed.
    // WrapOperation, not Redirect: clients like Lunar hook the same call, and two Redirects can't chain.
    @WrapOperation(method = "handleChatInput", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;sendChat(Ljava/lang/String;)V"))
    private void sendChatOrDm(ClientPacketListener connection, String message, Operation<Void> original) {
        TabManager tabManager = TabManager.getInstance();
        tabManager.noteOutgoingMessage();

        // Channel with a send command: the line runs as a client command and never reaches the server.
        SendCommandRouter.Result route = SendCommandRouter.route(
                tabManager.getOutgoingSendCommand(), message, ClientCommandRunner::hasRoot);
        if (route.action() == SendCommandRouter.Action.RUN_CLIENT_COMMAND) {
            ClientCommandRunner.run(route.command());
            return;
        }
        if (route.action() == SendCommandRouter.Action.BLOCKED) {
            tabManager.noteLocalNotice(route.notice());
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.sendSystemMessage(Component.literal(route.notice()));
            }
            return;
        }

        String dmCommand = tabManager.getOutgoingDmCommand(message);
        if (dmCommand != null) {
            connection.sendCommand(dmCommand);
        } else {
            String conversationExit = tabManager.takeConversationExitCommand();
            if (conversationExit != null) {
                connection.sendCommand(conversationExit);
            }
            original.call(connection, message);
        }
    }
}
