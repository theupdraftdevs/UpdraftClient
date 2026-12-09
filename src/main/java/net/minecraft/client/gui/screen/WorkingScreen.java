package net.minecraft.client.gui.screen;

import net.minecraft.client.gui.chat.NarratorChatListener;
import net.minecraft.client.gui.theme.ClientTheme;
import net.minecraft.client.gui.theme.LoadingBackground;
import net.minecraft.client.gui.theme.LoadingOverlay;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Objects;

@OnlyIn(Dist.CLIENT)
public class WorkingScreen extends Screen implements IProgressUpdate {
    private String title = "";
    private String stage = "";
    private int progress;
    private boolean doneWorking;

    public WorkingScreen() {
        super(NarratorChatListener.field_216868_a);
    }

    public boolean shouldCloseOnEsc() {
        return false;
    }

    public void displaySavingString(ITextComponent component) {
        this.resetProgressAndMessage(component);
    }

    public void resetProgressAndMessage(ITextComponent component) {
        this.title = component.getFormattedText();
        this.displayLoadingString(new TranslationTextComponent("progress.working"));
    }

    public void displayLoadingString(ITextComponent component) {
        this.stage = component.getFormattedText();
        this.setLoadingProgress(0);
    }

    public void setLoadingProgress(int progress) {
        this.progress = progress;
    }

    public void setDoneWorking() {
        this.doneWorking = true;
    }

    public void render(int p_render_1_, int p_render_2_, float p_render_3_) {
        if (this.doneWorking) {
            if (!this.mc.isConnectedToRealms()) {
                this.mc.displayGuiScreen((Screen) null);
            }

        } else {
            long now = Util.milliTime();
            LoadingBackground.renderBlurredCover(this.width, this.height, 1.0F);

            int logoMaxH = MathHelper.clamp((int) ((float) this.height * 0.17F), 28, 66);
            int logoMaxW = Math.min(this.width - 80, 420);
            int logoH = LoadingOverlay.logoHeightForWidth(logoMaxW, logoMaxH);
            int barW = Math.min(330, Math.max(140, this.width - 100));
            int barH = 10;
            int blockH = logoH + 18 + 12 + 16 + barH + 10 + 10;
            int top = Math.max(30, (this.height - blockH) / 2 - this.height / 12);
            int cx = this.width / 2;

            LoadingOverlay.renderLogo(cx, top, logoMaxW, logoMaxH, 1.0F);

            int y = top + logoH + 18;
            String heading = Objects.equals(this.title, "") ? "Working" : this.title;
            this.drawCenteredString(this.font, heading, cx, y, 0xA8B8B1);
            y += 16;

            int pct = MathHelper.clamp(this.progress, 0, 100);
            ClientTheme.renderProgressBar(cx - barW / 2, y, barW, barH, pct / 100.0F, 1.0F);
            y += barH + 10;

            String status = Objects.equals(this.stage, "") ? pct + "%" : this.stage + "  " + pct + "%";
            this.drawCenteredString(this.font, status, cx, y, 0xFFE3F6F2);

            LoadingOverlay.renderTip(cx, this.height - 44, this.width - 48, now, 1.0F);
            super.render(p_render_1_, p_render_2_, p_render_3_);
        }
    }
}
