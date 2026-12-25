package meatbox.ui;

import meatbox.core.Sim;
import meatbox.core.World;
import meatbox.land.Region;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * =============================================================================
 *  REGION VIEW  -  the 320 km regional map, as text or as a PNG.
 * =============================================================================
 *    java -cp out meatbox.Main --region 100              100 years, then the map as text
 *    java -cp out meatbox.Main --region-snapshot 100 r.png   the same as a picture
 *
 *  Looks only: it reads w.region and the bands' places and changes nothing.
 */
public final class RegionView {
    private RegionView() {}

    /** Runs the world for years (fixed seed), then prints the map, its key, the region summary and the bands. */
    public static void printText(World w, Sim sim, int years, java.io.PrintStream out) {
        run(w, sim, years);
        out.print(Region.ascii(w));
        out.println(Region.key());
        out.println(Region.summary(w));
        out.print(meatbox.society.Report.bands(w));
    }

    /** Runs the sim `years` years. */
    static void run(World w, Sim sim, int years) {
        for (int d = 0; d < years * 365 && w.popCount > 0; d++) sim.day();
    }

    static final int PX = 8;
    static final Color[] COL = {
        new Color(0x2B5C8A), new Color(0x4F8FC0), new Color(0x6B8F6B), new Color(0xB5C77A),
        new Color(0x8DB36A), new Color(0x7A9455), new Color(0x9C8B66), new Color(0xD8D4CC)};

    /**
     * --region: runs `years` years, then draws the regional map (ground, bands, farmed land, the frontier) to a PNG.
     */
    public static void snapshot(World w, Sim sim, int years, String file) throws java.io.IOException {
        run(w, sim, years);
        Region g = w.region;
        int mw = Region.W * PX, mh = Region.H * PX, legend = 150;
        BufferedImage img = new BufferedImage(mw + 260, Math.max(mh, 400) + 40, BufferedImage.TYPE_INT_RGB);
        Graphics2D gr = img.createGraphics();
        gr.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        gr.setColor(new Color(0x111111));
        gr.fillRect(0, 0, img.getWidth(), img.getHeight());
        for (int i = 0; i < Region.N; i++) {
            Color c = COL[g.ground[i]];
            if (g.ground[i] > Region.R_LAKE) {                       // shade by height
                float f = Math.max(0.55f, 1f - g.elev[i] / 4000f);
                c = new Color((int) (c.getRed() * f), (int) (c.getGreen() * f), (int) (c.getBlue() * f));
            }
            gr.setColor(c);
            gr.fillRect((i % Region.W) * PX, (i / Region.W) * PX, PX, PX);
        }
        for (int i = 0; i < Region.N; i++) {                         // farmers' land, by their share
            float f = g.farmShare[i];
            if (f < 0.05f || g.ground[i] <= Region.R_LAKE) continue;
            gr.setColor(new Color(224, 160, 48, (int) (f * 110)));
            gr.fillRect((i % Region.W) * PX, (i / Region.W) * PX, PX, PX);
        }
        gr.setColor(new Color(0x3F7FD0));                            // rivers: to the cell they run into
        gr.setStroke(new BasicStroke(2f));
        for (int i = 0; i < Region.N; i++) {
            if (!g.river[i] || g.ground[i] <= Region.R_LAKE || g.down[i] < 0) continue;
            int x = i % Region.W, y = i / Region.W;
            int nx = x + World.DIR_DX[g.down[i]], ny = y + World.DIR_DY[g.down[i]];
            gr.drawLine(x * PX + PX / 2, y * PX + PX / 2, nx * PX + PX / 2, ny * PX + PX / 2);
        }
        // the local map's footprint
        gr.setColor(new Color(255, 255, 255, 140));
        gr.setStroke(new BasicStroke(1f));
        double x0 = (-g.firstX * 0.5 + Region.HALF_KM) / Region.CELL_KM * PX, y0 = (-g.firstY * 0.5 + Region.HALF_KM) / Region.CELL_KM * PX;
        gr.drawRect((int) x0, (int) y0, (int) (32.0 / Region.CELL_KM * PX), (int) (12.0 / Region.CELL_KM * PX));
        gr.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        for (int b = 0; b < w.nBands; b++) {
            if (!w.bandAlive[b]) continue;
            int x = (int) ((w.bandX[b] + Region.HALF_KM) / (double) Region.CELL_KM * PX), y = (int) ((w.bandY[b] + Region.HALF_KM) / (double) Region.CELL_KM * PX);
            boolean farms = g.farmDay[b] != 0;
            int r = 4 + (int) Math.min(8, Math.sqrt(w.bandPop[b]) / 2);
            gr.setColor(farms ? new Color(0xE0A030) : new Color(0xC04040));
            gr.fillOval(x - r, y - r, 2 * r, 2 * r);
            gr.setColor(Color.WHITE);
            gr.drawString(String.valueOf(Region.bandChar(b)), x + r, y - r);
        }
        int hx = (int) ((double) Region.HALF_KM / Region.CELL_KM * PX), hy = hx;
        gr.setColor(Color.WHITE);
        gr.fillRect(hx - 4, hy - 4, 9, 9);
        gr.setColor(Color.BLACK);
        gr.drawRect(hx - 4, hy - 4, 9, 9);
        // key
        int lx = mw + 16, ly = 20;
        gr.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        gr.setColor(Color.WHITE);
        gr.drawString("Region, year " + years + " (" + Region.W * Region.CELL_KM + " km across)", lx, ly);
        ly += 24;
        for (int k = 0; k < Region.NR; k++) {
            gr.setColor(COL[k]); gr.fillRect(lx, ly - 11, 14, 14);
            gr.setColor(Color.WHITE); gr.drawString(Region.R_NAME[k], lx + 22, ly);
            ly += 20;
        }
        gr.setColor(new Color(0x3F7FD0)); gr.fillRect(lx, ly - 6, 14, 3);
        gr.setColor(Color.WHITE); gr.drawString("river", lx + 22, ly); ly += 20;
        gr.setColor(new Color(0xC04040)); gr.fillOval(lx + 2, ly - 10, 10, 10);
        gr.setColor(Color.WHITE); gr.drawString("foraging band (size = people)", lx + 22, ly); ly += 20;
        gr.setColor(new Color(0xE0A030)); gr.fillOval(lx + 2, ly - 10, 10, 10);
        gr.setColor(Color.WHITE); gr.drawString("farming band", lx + 22, ly); ly += 20;
        gr.setColor(new Color(224, 160, 48, 110)); gr.fillRect(lx, ly - 11, 14, 14);
        gr.setColor(Color.WHITE); gr.drawString("farmers' land (the frontier)", lx + 22, ly); ly += 20;
        gr.fillRect(lx + 2, ly - 10, 9, 9); gr.drawString("our camp", lx + 22, ly); ly += 20;
        gr.drawRect(lx, ly - 10, 14, 6); gr.drawString("the local 32 x 12 km map", lx + 22, ly); ly += 28;
        int alive = 0, people = 0, farming = 0;
        for (int b = 0; b < w.nBands; b++) if (w.bandAlive[b]) { alive++; people += w.bandPop[b]; if (g.farmDay[b] != 0) farming++; }
        gr.drawString(alive + " bands, " + people + " people", lx, ly); ly += 18;
        gr.drawString("us: " + w.popCount + " people", lx, ly); ly += 18;
        gr.drawString(farming + " bands farm", lx, ly);
        gr.dispose();
        javax.imageio.ImageIO.write(img, "png", new java.io.File(file));
    }
}
