import javax.imageio.*;
import javax.imageio.metadata.*;
import javax.imageio.stream.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.io.File;
import java.util.*;
import java.util.List;

/**
 * Programmatic layered asset & preview generator for JARVIS Global HUD (480x480 Wear OS WFF).
 * Reconstructs every HUD layer independently with glow, dot-matrix holographic world map,
 * city network arcs, animation frames, radar sweep, AOD dimmed map, 5 theme previews & GIF.
 */
public class AssetGenerator {
    static final int SIZE = 480;
    static final int MAP_W = 320;
    static final int MAP_H = 156;

    // 7 Global network hubs mapped to (MAP_W x MAP_H) coordinates
    static final double[][] CITIES = {
        { 98, 114}, // 0: Sao Paulo (Brazil - highlighted)
        { 80,  54}, // 1: New York
        {154,  40}, // 2: London
        {200,  72}, // 3: Dubai
        {272,  54}, // 4: Tokyo
        {248,  96}, // 5: Singapore
        {284, 126}  // 6: Sydney
    };

    static final int[][] CONNECTIONS = {
        {0, 1}, {0, 2}, {1, 2}, {2, 3}, {3, 4}, {3, 5}, {5, 4}, {5, 6}, {2, 4}, {0, 3}
    };

    // Approximate continent polygons in normalized [0..1, 0..1] map coordinates
    static final double[][][] CONTINENTS = {
        // North America
        {{0.04,0.22},{0.11,0.14},{0.21,0.10},{0.32,0.12},{0.35,0.20},{0.28,0.34},{0.25,0.44},{0.20,0.48},{0.15,0.44},{0.11,0.35},{0.07,0.28}},
        // Greenland
        {{0.33,0.06},{0.41,0.05},{0.43,0.14},{0.37,0.18},{0.32,0.13}},
        // South America (Brazil prominently represented)
        {{0.22,0.50},{0.28,0.50},{0.35,0.58},{0.37,0.67},{0.33,0.78},{0.28,0.91},{0.24,0.93},{0.22,0.80},{0.19,0.65},{0.20,0.55}},
        // Europe
        {{0.44,0.24},{0.48,0.15},{0.56,0.12},{0.61,0.18},{0.58,0.29},{0.52,0.33},{0.46,0.32}},
        // UK
        {{0.45,0.21},{0.48,0.21},{0.48,0.27},{0.45,0.27}},
        // Africa
        {{0.45,0.37},{0.54,0.36},{0.61,0.42},{0.64,0.52},{0.59,0.68},{0.55,0.80},{0.50,0.79},{0.47,0.64},{0.42,0.51},{0.42,0.43}},
        // Asia
        {{0.60,0.16},{0.72,0.12},{0.86,0.16},{0.94,0.23},{0.91,0.36},{0.84,0.47},{0.77,0.56},{0.71,0.54},{0.67,0.46},{0.61,0.41},{0.58,0.30}},
        // Japan
        {{0.86,0.28},{0.89,0.27},{0.89,0.37},{0.85,0.38}},
        // Indonesia / SE Asia islands
        {{0.75,0.60},{0.84,0.61},{0.85,0.66},{0.76,0.66}},
        // Australia / Oceania
        {{0.81,0.70},{0.91,0.70},{0.94,0.79},{0.91,0.88},{0.82,0.86},{0.79,0.78}}
    };

    static class ThemeSpec {
        String id, name;
        Color primary, secondary, mapTint;
        ThemeSpec(String id, String name, int p, int s, int m) {
            this.id = id; this.name = name;
            this.primary = new Color(p); this.secondary = new Color(s); this.mapTint = new Color(m);
        }
    }

    static final ThemeSpec[] THEMES = {
        new ThemeSpec("jarvis_original", "JARVIS ORIGINAL", 0xFF9E1B, 0x00E5FF, 0x2979FF),
        new ThemeSpec("iron_man",        "IRON MAN",        0xFF2A2A, 0xFFD54F, 0xFF5252),
        new ThemeSpec("cyberpunk",       "CYBERPUNK",       0xFF2EC4, 0x9D4EDD, 0x00BBF9),
        new ThemeSpec("military",        "MILITARY",        0x66BB6A, 0xFFB300, 0x43A047),
        new ThemeSpec("ice",             "ICE",             0xE0F7FA, 0x4FC3F7, 0x81D4FA)
    };

    public static void main(String[] args) throws Exception {
        File root = new File(args.length > 0 ? args[0] : ".");
        File resDir = new File(root, "watchface/src/main/res/drawable-nodpi");
        File assetsMaps = new File(root, "assets/maps");
        File assetsAnim = new File(root, "assets/animations");
        File assetsIcons = new File(root, "assets/icons");
        File assetsThemes = new File(root, "assets/themes");
        File assetsPreviews = new File(root, "assets/previews");
        for (File d : new File[]{resDir, assetsMaps, assetsAnim, assetsIcons, assetsThemes, assetsPreviews}) {
            d.mkdirs();
        }

        // 1. Structural dark metallic base chrome
        BufferedImage baseChrome = renderBaseChrome();
        savePng(baseChrome, new File(resDir, "hud_base_chrome.png"));

        // 2. White-alpha tintable primary & secondary HUD glow frames (tinted dynamically in WFF!)
        BufferedImage glowPrimary = renderGlowPrimary(Color.WHITE);
        savePng(glowPrimary, new File(resDir, "hud_glow_primary.png"));

        BufferedImage glowSecondary = renderGlowSecondary(Color.WHITE);
        savePng(glowSecondary, new File(resDir, "hud_glow_secondary.png"));

        // 3. Holographic Dot-Matrix World Map (JARVIS palette: Americas magenta/violet->blue, Brazil highlighted, Eurafrica/Asia/Oceania electric blue/cyan)
        BufferedImage worldMap = renderWorldMap(false);
        savePng(worldMap, new File(resDir, "world_map_hologram.png"));
        savePng(worldMap, new File(assetsMaps, "world_map_hologram.png"));

        // 4. AOD Ultra-Dim World Map (burn-in safe, low pixel density)
        BufferedImage worldMapAod = renderWorldMap(true);
        savePng(worldMapAod, new File(resDir, "world_map_aod.png"));
        savePng(worldMapAod, new File(assetsMaps, "world_map_aod.png"));

        // 5. Day/Night Terminator Overlay
        BufferedImage dayNight = renderDayNightOverlay();
        savePng(dayNight, new File(resDir, "hud_day_night_band.png"));
        savePng(dayNight, new File(assetsMaps, "hud_day_night_band.png"));

        // 6. 8-Frame Network Energy Particle & Ripple Animation Sequence
        BufferedImage[] animFrames = new BufferedImage[8];
        for (int f = 0; f < 8; f++) {
            animFrames[f] = renderNetworkAnimFrame(f, 8);
            savePng(animFrames[f], new File(resDir, "anim_network_" + f + ".png"));
            savePng(animFrames[f], new File(assetsAnim, "anim_network_" + f + ".png"));
        }

        // 7. Declarative Radar Sweep (rotated smoothly in WFF)
        BufferedImage radarSweep = renderRadarSweep();
        savePng(radarSweep, new File(resDir, "hud_radar_sweep.png"));
        savePng(radarSweep, new File(assetsAnim, "hud_radar_sweep.png"));

        // 8. Declarative Pulse Ring (scaled & faded in WFF)
        BufferedImage pulseRing = renderPulseRing();
        savePng(pulseRing, new File(resDir, "hud_pulse_ring.png"));
        savePng(pulseRing, new File(assetsAnim, "hud_pulse_ring.png"));

        // 9. Lower-Center Equalizer / Decorative Bar Chart Layer
        BufferedImage decoBars = renderDecoBars(0);
        savePng(decoBars, new File(resDir, "hud_bars_deco.png"));

        // 10. Crisp Vector-rendered HUD Icons
        saveIcon(resDir, assetsIcons, "ic_hud_batt.png", "batt");
        saveIcon(resDir, assetsIcons, "ic_hud_heart.png", "heart");
        saveIcon(resDir, assetsIcons, "ic_hud_steps.png", "steps");
        saveIcon(resDir, assetsIcons, "ic_hud_rain.png", "rain");
        saveIcon(resDir, assetsIcons, "ic_hud_usd.png", "usd");
        saveIcon(resDir, assetsIcons, "ic_hud_btc.png", "btc");
        saveIcon(resDir, assetsIcons, "ic_hud_globe.png", "globe");
        saveIcon(resDir, assetsIcons, "ic_hud_sync.png", "sync");

        // 11. Render Full Theme Previews + WatchFace Preview Icon + AOD Preview + Animated GIF
        BufferedImage[] themePreviews = new BufferedImage[THEMES.length];
        for (int i = 0; i < THEMES.length; i++) {
            themePreviews[i] = renderFullPreview(THEMES[i], baseChrome, worldMap, animFrames[0], 0);
            savePng(themePreviews[i], new File(assetsThemes, "preview_" + THEMES[i].id + ".png"));
            if (i == 0) {
                savePng(themePreviews[i], new File(assetsPreviews, "preview_jarvis_original.png"));
                savePng(themePreviews[i], new File(resDir, "preview_watchface.png"));
            }
        }

        // Theme grid comparison
        BufferedImage grid = new BufferedImage(SIZE * 3, SIZE * 2, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gg = setupG2(grid);
        gg.setColor(new Color(0x05070B));
        gg.fillRect(0, 0, grid.getWidth(), grid.getHeight());
        for (int i = 0; i < THEMES.length; i++) {
            int col = i % 3;
            int row = i / 3;
            gg.drawImage(themePreviews[i], col * SIZE, row * SIZE, null);
        }
        BufferedImage aodPreview = renderAodPreview(worldMapAod);
        savePng(aodPreview, new File(assetsPreviews, "preview_aod.png"));
        gg.drawImage(aodPreview, 2 * SIZE, SIZE, null);
        gg.dispose();
        savePng(grid, new File(assetsPreviews, "preview_themes_and_aod.png"));

        // Animated GIF for README (16 frames, 120ms delay)
        List<BufferedImage> gifFrames = new ArrayList<>();
        for (int f = 0; f < 16; f++) {
            BufferedImage frame = renderFullPreview(THEMES[0], baseChrome, worldMap, animFrames[f % 8], f);
            gifFrames.add(scaleImage(frame, 360, 360));
        }
        saveAnimatedGif(gifFrames, new File(assetsPreviews, "jarvis_hud_animated.gif"), 120);

        System.out.println("AssetGenerator completed successfully! Generated all WFF layers, 5 themes, AOD & GIF.");
    }

    static Graphics2D setupG2(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    static BufferedImage renderBaseChrome() {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        // Pure OLED black circular base
        g.setColor(Color.BLACK);
        g.fillOval(0, 0, SIZE, SIZE);

        // Subtle dark metallic bezel ring
        g.setStroke(new BasicStroke(3.0f));
        g.setColor(new Color(0x1E2530));
        g.drawOval(4, 4, SIZE - 8, SIZE - 8);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(0x2B3442));
        g.drawOval(16, 16, SIZE - 32, SIZE - 32);

        // Subtle holographic grid in center map zone
        g.setColor(new Color(0x16, 0x26, 0x38, 95));
        g.setStroke(new BasicStroke(0.8f));
        for (int x = 80; x <= 400; x += 24) {
            g.drawLine(x, 162, x, 316);
        }
        for (int y = 166; y <= 316; y += 22) {
            g.drawLine(80, y, 400, y);
        }

        // Dark translucent module backdrops
        g.setColor(new Color(0x06, 0x0A, 0x12, 210));
        g.fill(chamferRect(68, 72, 164, 84, 14));   // Top-left Time/Date
        g.fill(chamferRect(240, 74, 174, 80, 12));  // Top-right Metrics
        g.fill(chamferRect(34, 206, 78, 52, 10));   // Left Weather
        g.fill(chamferRect(34, 266, 78, 52, 10));   // Left USD
        g.fill(chamferRect(366, 206, 80, 102, 12)); // Right BTC
        g.fill(chamferRect(66, 354, 348, 44, 12));  // Bottom info strip

        // Structural steel gray dividers
        g.setColor(new Color(0x45, 0x55, 0x6A, 170));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(chamferRect(240, 74, 174, 24, 6));
        g.draw(chamferRect(240, 102, 174, 24, 6));
        g.draw(chamferRect(240, 130, 174, 24, 6));
        g.drawLine(190, 360, 190, 392);
        g.drawLine(306, 360, 306, 392);

        // Segmented bar background tracks (10 slots each)
        g.setColor(new Color(0x1E, 0x26, 0x33, 210));
        for (int row = 0; row < 3; row++) {
            int y = 80 + row * 28;
            for (int seg = 0; seg < 10; seg++) {
                g.fillRoundRect(342 + seg * 6, y, 4, 12, 1, 1);
            }
        }

        g.dispose();
        return img;
    }

    static BufferedImage renderGlowPrimary(Color c) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);

        // Glowing outer arcs (top-left, top-right, bottom-left, bottom-right)
        drawGlowingArc(g, 12, 12, SIZE - 24, SIZE - 24, 52, 26, c, 4.0f);
        drawGlowingArc(g, 12, 12, SIZE - 24, SIZE - 24, 102, 26, c, 4.0f);
        drawGlowingArc(g, 12, 12, SIZE - 24, SIZE - 24, 232, 26, c, 4.0f);
        drawGlowingArc(g, 12, 12, SIZE - 24, SIZE - 24, 282, 26, c, 4.0f);
        drawGlowingArc(g, 12, 12, SIZE - 24, SIZE - 24, 152, 22, c, 3.5f);
        drawGlowingArc(g, 12, 12, SIZE - 24, SIZE - 24, 6, 22, c, 3.5f);

        // 12, 6, 3, 9 o'clock triangular markers
        drawGlowTriangle(g, 240, 20, 232, 8, 248, 8, c);
        drawGlowTriangle(g, 240, 460, 232, 472, 248, 472, c);
        drawGlowTriangle(g, 18, 240, 8, 233, 8, 247, c);
        drawGlowTriangle(g, 462, 240, 472, 233, 472, 247, c);

        // Top & bottom small tick marks flanking triangles
        g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(c, 220));
        for (int a : new int[]{75, 79, 83, 97, 101, 105, 255, 259, 263, 277, 281, 285}) {
            double rad = Math.toRadians(a);
            int x1 = (int)(240 + 220 * Math.cos(rad));
            int y1 = (int)(240 - 220 * Math.sin(rad));
            int x2 = (int)(240 + 229 * Math.cos(rad));
            int y2 = (int)(240 - 229 * Math.sin(rad));
            g.drawLine(x1, y1, x2, y2);
        }

        // Top HUD crown bar
        Path2D topBar = new Path2D.Double();
        topBar.moveTo(156, 48); topBar.lineTo(174, 56); topBar.lineTo(306, 56); topBar.lineTo(324, 48);
        drawGlowingShape(g, topBar, c, 2.5f);

        // Chamfered frames: Top-Left Time/Date, Right BTC, Bottom strip
        drawGlowingShape(g, chamferRect(68, 72, 164, 84, 14), c, 1.8f);
        drawGlowingShape(g, new Line2D.Double(86, 131, 224, 131), c, 1.4f); // Divider between time & date
        drawGlowingShape(g, chamferRect(366, 206, 80, 102, 12), c, 1.8f);
        drawGlowingShape(g, chamferRect(66, 354, 348, 44, 12), c, 1.6f);

        // Bottom dot-matrix glow strip (like reference image)
        for (int i = 0; i < 15; i++) {
            int x = 166 + i * 10;
            g.setColor(withAlpha(c, 90));
            g.fillRect(x - 1, 417, 7, 9);
            g.setColor(withAlpha(c, 240));
            g.fillRect(x, 418, 5, 7);
        }

        // Bottom accent lines
        drawGlowingShape(g, new Line2D.Double(128, 408, 352, 408), c, 1.4f);
        drawGlowingShape(g, new Line2D.Double(140, 442, 340, 442), c, 1.8f);

        // Vertical "TIME" label on left of clock box
        g.setColor(withAlpha(c, 200));
        g.setFont(new Font("SansSerif", Font.BOLD, 8));
        Graphics2D gr = (Graphics2D) g.create();
        gr.rotate(-Math.PI / 2, 79, 118);
        gr.drawString("HORA", 79, 118);
        gr.dispose();

        g.dispose();
        return img;
    }

    static BufferedImage renderGlowSecondary(Color c) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);

        // Left Weather & USD chamfered frames
        drawGlowingShape(g, chamferRect(34, 206, 78, 52, 10), c, 1.6f);
        drawGlowingShape(g, chamferRect(34, 266, 78, 52, 10), c, 1.6f);

        // Top-right frame outline
        drawGlowingShape(g, chamferRect(240, 74, 174, 80, 12), c, 1.4f);

        // Left & Right curved equalizer bezel ticks
        g.setStroke(new BasicStroke(2.2f));
        for (int i = -14; i <= 14; i++) {
            double angleL = Math.toRadians(180 + i * 2.1);
            double angleR = Math.toRadians(i * 2.1);
            int alpha = 110 + (int)(130 * (1.0 - Math.abs(i) / 16.0));
            g.setColor(withAlpha(c, alpha));
            drawRadialTick(g, angleL, 212, 222);
            drawRadialTick(g, angleR, 212, 222);
        }

        g.dispose();
        return img;
    }

    static BufferedImage renderWorldMap(boolean aod) {
        BufferedImage img = new BufferedImage(MAP_W, MAP_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);

        // Build continent Path2D shapes
        List<Path2D> shapes = new ArrayList<>();
        for (double[][] poly : CONTINENTS) {
            Path2D p = new Path2D.Double();
            p.moveTo(poly[0][0] * MAP_W, poly[0][1] * MAP_H);
            for (int i = 1; i < poly.length; i++) {
                p.lineTo(poly[i][0] * MAP_W, poly[i][1] * MAP_H);
            }
            p.closePath();
            shapes.add(p);
        }

        if (!aod) {
            // Soft neon underglow behind continents
            for (int sIdx = 0; sIdx < shapes.size(); sIdx++) {
                Path2D p = shapes.get(sIdx);
                Color baseGlow = (sIdx <= 2) ? new Color(0xC8, 0x3C, 0xFF, 45) : new Color(0x00, 0x88, 0xFF, 45);
                g.setColor(baseGlow);
                g.fill(p);
            }
        }

        // Dot-matrix halftone rendering of continents
        int step = aod ? 6 : 4;
        for (int y = 4; y < MAP_H - 4; y += step) {
            for (int x = 4; x < MAP_W - 4; x += step) {
                boolean inside = false;
                boolean isBrazil = false;
                for (int sIdx = 0; sIdx < shapes.size(); sIdx++) {
                    if (shapes.get(sIdx).contains(x, y)) {
                        inside = true;
                        if (sIdx == 2 && x >= 82 && x <= 118 && y >= 88 && y <= 128) {
                            isBrazil = true;
                        }
                        break;
                    }
                }
                if (inside) {
                    if (aod) {
                        g.setColor(isBrazil ? new Color(0x55, 0xA8, 0xCC, 130) : new Color(0x38, 0x62, 0x88, 85));
                        g.fillOval(x - 1, y - 1, 2, 2);
                    } else {
                        Color dotColor;
                        float nx = (float) x / MAP_W;
                        if (isBrazil) {
                            dotColor = new Color(0x00, 0xFF, 0xD5, 240); // Highlight Brazil in luminous cyan-emerald
                        } else if (nx < 0.20f) {
                            dotColor = new Color(0xFF, 0x45, 0x88, 225); // West Americas crimson-magenta
                        } else if (nx < 0.38f) {
                            dotColor = new Color(0xA6, 0x4A, 0xFF, 225); // Central/East Americas violet-purple
                        } else if (nx < 0.65f) {
                            dotColor = new Color(0x00, 0xC8, 0xFF, 230); // Europe & Africa electric cyan-blue
                        } else {
                            dotColor = new Color(0x1E, 0x88, 0xFF, 225); // Asia & Oceania electric blue
                        }
                        g.setColor(dotColor);
                        g.fillOval(x - 1, y - 1, 3, 3);
                    }
                }
            }
        }

        if (!aod) {
            // Curved luminous network arcs between global hubs
            for (int[] conn : CONNECTIONS) {
                double[] a = CITIES[conn[0]];
                double[] b = CITIES[conn[1]];
                QuadCurve2D curve = makeArc(a, b);
                g.setStroke(new BasicStroke(2.6f));
                g.setColor(new Color(0x00, 0xE5, 0xFF, 45));
                g.draw(curve);
                g.setStroke(new BasicStroke(1.1f));
                g.setColor(new Color(0x90, 0xF8, 0xFF, 165));
                g.draw(curve);
            }

            // Glowing city nodes (Sao Paulo largest & brightest)
            for (int i = 0; i < CITIES.length; i++) {
                double cx = CITIES[i][0], cy = CITIES[i][1];
                int r = (i == 0) ? 11 : 7;
                RadialGradientPaint rgp = new RadialGradientPaint(
                    new Point2D.Double(cx, cy), r,
                    new float[]{0f, 0.35f, 1f},
                    new Color[]{Color.WHITE, (i == 0) ? new Color(0x00, 0xFF, 0xC8, 220) : new Color(0x00, 0xE5, 0xFF, 200), new Color(0, 229, 255, 0)}
                );
                g.setPaint(rgp);
                g.fillOval((int)(cx - r), (int)(cy - r), r * 2, r * 2);
            }
        }

        g.dispose();
        return img;
    }

    static BufferedImage renderDayNightOverlay() {
        BufferedImage img = new BufferedImage(MAP_W, MAP_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        // Smooth night shadow band (half-globe width)
        LinearGradientPaint lgp = new LinearGradientPaint(
            0, 0, MAP_W, 0,
            new float[]{0f, 0.22f, 0.35f, 0.65f, 0.78f, 1f},
            new Color[]{
                new Color(0, 0, 12, 0),
                new Color(0, 0, 16, 15),
                new Color(2, 6, 20, 115),
                new Color(2, 6, 20, 115),
                new Color(0, 0, 16, 15),
                new Color(0, 0, 12, 0)
            }
        );
        g.setPaint(lgp);
        g.fillRect(0, 0, MAP_W, MAP_H);
        g.dispose();
        return img;
    }

    static BufferedImage renderNetworkAnimFrame(int frame, int total) {
        BufferedImage img = new BufferedImage(MAP_W, MAP_H, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        double t = (double) frame / total;

        // Moving luminous energy particles along every connection arc
        for (int idx = 0; idx < CONNECTIONS.length; idx++) {
            double[] a = CITIES[CONNECTIONS[idx][0]];
            double[] b = CITIES[CONNECTIONS[idx][1]];
            double pt = (t + idx * 0.13) % 1.0;
            Point2D pos = evalArc(a, b, pt);
            RadialGradientPaint rgp = new RadialGradientPaint(
                pos, 6f,
                new float[]{0f, 0.4f, 1f},
                new Color[]{Color.WHITE, new Color(0x00, 0xF0, 0xFF, 220), new Color(0x00, 0xE5, 0xFF, 0)}
            );
            g.setPaint(rgp);
            g.fillOval((int)(pos.getX() - 6), (int)(pos.getY() - 6), 12, 12);
        }

        // Expanding radar ripples on Sao Paulo, London, Tokyo
        int[] hubs = {0, 2, 4};
        for (int hIdx = 0; hIdx < hubs.length; hIdx++) {
            double[] c = CITIES[hubs[hIdx]];
            double rt = (t + hIdx * 0.33) % 1.0;
            int radius = 4 + (int)(rt * 18);
            int alpha = (int)((1.0 - rt) * 200);
            g.setStroke(new BasicStroke(1.5f));
            g.setColor(new Color(0x00, 0xFF, 0xE5, Math.max(0, Math.min(255, alpha))));
            g.drawOval((int)(c[0] - radius), (int)(c[1] - radius), radius * 2, radius * 2);
        }

        g.dispose();
        return img;
    }

    static BufferedImage renderRadarSweep() {
        int s = 152;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        int cx = s / 2, cy = s / 2;

        // Concentric faint radar circles
        g.setStroke(new BasicStroke(1.0f));
        g.setColor(new Color(0x00, 0xE5, 0xFF, 45));
        g.drawOval(cx - 24, cy - 24, 48, 48);
        g.drawOval(cx - 48, cy - 48, 96, 96);
        g.drawOval(cx - 70, cy - 70, 140, 140);

        // Sweeping luminous cone (45 degrees)
        for (int a = 0; a < 45; a++) {
            int alpha = (int)((a / 45.0) * 105);
            g.setColor(new Color(0x00, 0xF0, 0xFF, alpha));
            g.fillArc(cx - 70, cy - 70, 140, 140, a, 2);
        }
        // Leading beam line
        double rad = Math.toRadians(45);
        g.setStroke(new BasicStroke(1.8f));
        g.setColor(new Color(0x80, 0xFF, 0xFF, 190));
        g.drawLine(cx, cy, (int)(cx + 70 * Math.cos(rad)), (int)(cy - 70 * Math.sin(rad)));

        g.dispose();
        return img;
    }

    static BufferedImage renderPulseRing() {
        int s = 48;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(new Color(0x00, 0xFF, 0xD5, 220));
        g.drawOval(4, 4, s - 8, s - 8);
        g.setStroke(new BasicStroke(4.5f));
        g.setColor(new Color(0x00, 0xE5, 0xFF, 70));
        g.drawOval(4, 4, s - 8, s - 8);
        g.dispose();
        return img;
    }

    static BufferedImage renderDecoBars(int phase) {
        int w = 220, h = 36;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        double[] baseHeights = {0.14, 0.20, 0.30, 0.44, 0.56, 0.88, 0.52, 0.40, 0.58, 0.46, 0.54, 0.72, 0.94, 0.62, 0.32, 0.18};
        Color[] palette = {
            new Color(0x00B4D8), new Color(0x00C8FF), new Color(0x00E5FF), new Color(0x00F5D4),
            new Color(0x38E4FF), new Color(0xFFB703), new Color(0xFF9E1B), new Color(0xFF8500),
            new Color(0xFF7B00), new Color(0xFF6B00), new Color(0xFF5400), new Color(0xFF3D3D),
            new Color(0xFF2A2A), new Color(0xFF2E4D), new Color(0xE63946), new Color(0xC1121F)
        };
        int barW = 9, gap = 4;
        int startX = 6;
        for (int i = 0; i < baseHeights.length; i++) {
            double wave = 0.12 * Math.sin(phase * 0.45 + i * 0.55);
            double frac = Math.max(0.12, Math.min(1.0, baseHeights[i] + wave));
            int bh = (int)(frac * (h - 4));
            int bx = startX + i * (barW + gap);
            int by = h - bh - 2;
            g.setColor(withAlpha(palette[i], 80));
            g.fillRoundRect(bx - 1, by - 1, barW + 2, bh + 2, 2, 2);
            g.setColor(palette[i]);
            g.fillRoundRect(bx, by, barW, bh, 2, 2);
        }
        g.dispose();
        return img;
    }

    static void saveIcon(File resDir, File assetsIcons, String filename, String kind) throws Exception {
        int s = 28;
        BufferedImage img = new BufferedImage(s, s, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        switch (kind) {
            case "batt":
                g.setColor(new Color(0x2EE56B));
                int[] bx = {15, 7, 13, 12, 21, 15};
                int[] by = {3, 15, 15, 25, 12, 12};
                g.fillPolygon(bx, by, 6);
                break;
            case "heart":
                g.setColor(new Color(0xFF3B5C));
                Path2D h = new Path2D.Double();
                h.moveTo(14, 24);
                h.curveTo(4, 17, 3, 9, 8.5, 6.5);
                h.curveTo(11.5, 5, 14, 8, 14, 10);
                h.curveTo(14, 8, 16.5, 5, 19.5, 6.5);
                h.curveTo(25, 9, 24, 17, 14, 24);
                g.fill(h);
                break;
            case "steps":
                g.setColor(new Color(0x00D4FF));
                g.fillOval(7, 5, 6, 11);
                g.fillOval(7, 17, 5, 4);
                g.fillOval(15, 9, 6, 11);
                g.fillOval(16, 21, 5, 4);
                break;
            case "rain":
                g.setColor(new Color(0x5CE1FF));
                g.setStroke(new BasicStroke(2.0f));
                g.drawArc(5, 8, 10, 9, 45, 225);
                g.drawArc(10, 5, 11, 11, 0, 180);
                g.drawArc(14, 9, 9, 8, -90, 180);
                g.drawLine(9, 17, 20, 17);
                g.drawLine(9, 20, 7, 25);
                g.drawLine(14, 20, 12, 25);
                g.drawLine(19, 20, 17, 25);
                break;
            case "usd":
                g.setColor(new Color(0x30E87A));
                g.setFont(new Font("SansSerif", Font.BOLD, 22));
                g.drawString("$", 8, 22);
                break;
            case "btc":
                g.setColor(new Color(0xFF9E1B));
                g.setFont(new Font("SansSerif", Font.BOLD, 21));
                g.drawString("\u20BF", 7, 22);
                break;
            case "globe":
                g.setColor(new Color(0x38D9FF));
                g.setStroke(new BasicStroke(1.6f));
                g.drawOval(4, 4, 20, 20);
                g.drawOval(9, 4, 10, 20);
                g.drawLine(4, 14, 24, 14);
                g.drawLine(6, 9, 22, 9);
                g.drawLine(6, 19, 22, 19);
                break;
            case "sync":
                g.setColor(new Color(0x00E5FF));
                g.setStroke(new BasicStroke(2.0f));
                g.drawArc(5, 5, 18, 18, 30, 130);
                g.drawArc(5, 5, 18, 18, 210, 130);
                g.fillPolygon(new int[]{21, 24, 18}, new int[]{8, 13, 12}, 3);
                g.fillPolygon(new int[]{7, 4, 10}, new int[]{20, 15, 16}, 3);
                break;
        }
        g.dispose();
        savePng(img, new File(resDir, filename));
        savePng(img, new File(assetsIcons, filename));
    }

    static BufferedImage renderFullPreview(ThemeSpec theme, BufferedImage baseChrome, BufferedImage worldMap, BufferedImage animFrame, int frameIdx) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        g.setClip(new Ellipse2D.Double(0, 0, SIZE, SIZE));

        g.drawImage(baseChrome, 0, 0, null);
        g.drawImage(renderGlowPrimary(theme.primary), 0, 0, null);
        g.drawImage(renderGlowSecondary(theme.secondary), 0, 0, null);

        // World map + rotating radar + animated particles
        g.drawImage(worldMap, 80, 158, null);
        Graphics2D rg = (Graphics2D) g.create();
        rg.rotate(Math.toRadians(frameIdx * 22.5), 240, 236);
        rg.drawImage(renderRadarSweep(), 164, 160, null);
        rg.dispose();
        g.drawImage(animFrame, 80, 158, null);

        // Top-Left Clock & Date (PT-BR)
        g.setColor(Color.WHITE);
        g.setFont(new Font("Monospaced", Font.BOLD, 46));
        g.drawString("10:39", 84, 120);
        g.setColor(theme.primary);
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("SÁB  12  DEZ", 95, 150);

        // Top-Right 3 Metrics
        g.setFont(new Font("SansSerif", Font.BOLD, 11));
        g.setColor(new Color(0xA8C5DA)); g.drawString("BAT", 262, 90);
        g.setColor(Color.WHITE); g.drawString("89%", 298, 90);
        drawSegBar(g, 342, 80, 9, new Color(0x2EE56B));

        g.setColor(new Color(0xA8C5DA)); g.drawString("FC", 262, 118);
        g.setColor(Color.WHITE); g.drawString("72 BPM", 290, 118);
        drawSegBar(g, 342, 108, 7, new Color(0xFF8C1A));

        g.setColor(new Color(0xA8C5DA)); g.drawString("PAS", 262, 146);
        g.setColor(Color.WHITE); g.drawString("8.463", 295, 146);
        drawSegBar(g, 342, 136, 8, theme.secondary);

        // Left Weather & USD/BRL
        g.setColor(theme.secondary);
        g.setFont(new Font("SansSerif", Font.BOLD, 10));
        g.drawString("26°C", 68, 226);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString("40%", 66, 246);

        g.setColor(new Color(0x30E87A));
        g.setFont(new Font("SansSerif", Font.BOLD, 10));
        g.drawString("USD", 68, 284);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString("5,84", 58, 304);

        // Right BTC panel + mini sparkline
        g.setColor(theme.primary);
        g.setFont(new Font("SansSerif", Font.BOLD, 12));
        g.drawString("₿ BTC", 384, 226);
        g.setColor(Color.WHITE);
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.drawString("$96.450", 374, 248);
        g.setColor(new Color(0x2EE56B));
        g.setFont(new Font("SansSerif", Font.BOLD, 11));
        g.drawString("+2,18% ▲", 376, 266);
        // Mini sparkline
        g.setStroke(new BasicStroke(1.8f));
        g.setColor(new Color(0x2EE56B));
        int[] sx = {374, 384, 394, 404, 414, 424, 434, 440};
        int[] sy = {298, 294, 296, 288, 291, 283, 285, 276};
        g.drawPolyline(sx, sy, sx.length);

        // Lower-Center Dynamic Bar Chart
        g.drawImage(renderDecoBars(frameIdx), 130, 312, null);

        // Bottom 3-Compartment Info Strip
        g.setColor(theme.secondary);
        g.setFont(new Font("SansSerif", Font.BOLD, 10));
        g.drawString("LUA CRESC.", 104, 372);
        g.setColor(Color.WHITE);
        g.drawString("ASSIS-SP", 104, 387);

        g.setColor(new Color(0x2EE56B));
        g.drawString("SYNC OK", 224, 372);
        g.setColor(Color.WHITE);
        g.drawString("10:35", 228, 387);

        g.setColor(theme.primary);
        g.drawString("UTC", 336, 372);
        g.setFont(new Font("Monospaced", Font.BOLD, 14));
        g.drawString("13:39", 324, 389);

        // Subtle theme badge when not original
        if (!theme.id.equals("jarvis_original")) {
            g.setColor(withAlpha(theme.primary, 190));
            g.setFont(new Font("SansSerif", Font.BOLD, 9));
            g.drawString(theme.name, 202, 436);
        }

        g.dispose();
        return img;
    }

    static BufferedImage renderAodPreview(BufferedImage worldMapAod) {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = setupG2(img);
        g.setColor(Color.BLACK);
        g.fillOval(0, 0, SIZE, SIZE);
        g.drawImage(worldMapAod, 80, 178, null);

        g.setColor(new Color(0xC8D8E4));
        g.setFont(new Font("Monospaced", Font.BOLD, 56));
        g.drawString("10:39", 148, 128);

        g.setColor(new Color(0xB88228));
        g.setFont(new Font("SansSerif", Font.BOLD, 16));
        g.drawString("SÁB 12 DEZ", 190, 158);

        g.setColor(new Color(0x5A9E6F));
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        g.drawString("BAT 89%", 204, 386);

        g.setColor(new Color(0x555E6B));
        g.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g.drawString("ALWAYS-ON DISPLAY (AOD)", 172, 424);
        g.dispose();
        return img;
    }

    static void drawSegBar(Graphics2D g, int x, int y, int filled, Color c) {
        for (int i = 0; i < filled; i++) {
            g.setColor(c);
            g.fillRoundRect(x + i * 6, y, 4, 12, 1, 1);
        }
    }

    static QuadCurve2D makeArc(double[] a, double[] b) {
        double mx = (a[0] + b[0]) / 2.0;
        double my = (a[1] + b[1]) / 2.0 - Math.hypot(b[0] - a[0], b[1] - a[1]) * 0.22;
        return new QuadCurve2D.Double(a[0], a[1], mx, my, b[0], b[1]);
    }

    static Point2D evalArc(double[] a, double[] b, double t) {
        double mx = (a[0] + b[0]) / 2.0;
        double my = (a[1] + b[1]) / 2.0 - Math.hypot(b[0] - a[0], b[1] - a[1]) * 0.22;
        double u = 1.0 - t;
        double x = u * u * a[0] + 2 * u * t * mx + t * t * b[0];
        double y = u * u * a[1] + 2 * u * t * my + t * t * b[1];
        return new Point2D.Double(x, y);
    }

    static Path2D chamferRect(double x, double y, double w, double h, double ch) {
        Path2D p = new Path2D.Double();
        p.moveTo(x + ch, y);
        p.lineTo(x + w - ch, y);
        p.lineTo(x + w, y + ch);
        p.lineTo(x + w, y + h - ch);
        p.lineTo(x + w - ch, y + h);
        p.lineTo(x + ch, y + h);
        p.lineTo(x, y + h - ch);
        p.lineTo(x, y + ch);
        p.closePath();
        return p;
    }

    static void drawGlowingShape(Graphics2D g, Shape s, Color c, float strokeW) {
        g.setStroke(new BasicStroke(strokeW * 3.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(c, 40));
        g.draw(s);
        g.setStroke(new BasicStroke(strokeW * 1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(c, 95));
        g.draw(s);
        g.setStroke(new BasicStroke(strokeW, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(withAlpha(c, 235));
        g.draw(s);
    }

    static void drawGlowingArc(Graphics2D g, int x, int y, int w, int h, int start, int extent, Color c, float strokeW) {
        drawGlowingShape(g, new Arc2D.Double(x, y, w, h, start, extent, Arc2D.OPEN), c, strokeW);
    }

    static void drawGlowTriangle(Graphics2D g, int x1, int y1, int x2, int y2, int x3, int y3, Color c) {
        Polygon poly = new Polygon(new int[]{x1, x2, x3}, new int[]{y1, y2, y3}, 3);
        g.setColor(withAlpha(c, 90));
        g.setStroke(new BasicStroke(4f));
        g.drawPolygon(poly);
        g.setColor(withAlpha(c, 245));
        g.fillPolygon(poly);
    }

    static void drawRadialTick(Graphics2D g, double rad, int r1, int r2) {
        int x1 = (int)(240 + r1 * Math.cos(rad));
        int y1 = (int)(240 - r1 * Math.sin(rad));
        int x2 = (int)(240 + r2 * Math.cos(rad));
        int y2 = (int)(240 - r2 * Math.sin(rad));
        g.drawLine(x1, y1, x2, y2);
    }

    static Color withAlpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    static BufferedImage scaleImage(BufferedImage src, int w, int h) {
        BufferedImage dst = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = setupG2(dst);
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, w, h);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return dst;
    }

    static void savePng(BufferedImage img, File out) throws Exception {
        ImageIO.write(img, "png", out);
    }

    static void saveAnimatedGif(List<BufferedImage> frames, File out, int delayMs) throws Exception {
        ImageWriter writer = ImageIO.getImageWritersBySuffix("gif").next();
        try (ImageOutputStream ios = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(ios);
            writer.prepareWriteSequence(null);
            for (BufferedImage frame : frames) {
                ImageWriteParam params = writer.getDefaultWriteParam();
                ImageTypeSpecifier type = ImageTypeSpecifier.createFromBufferedImageType(BufferedImage.TYPE_INT_RGB);
                IIOMetadata meta = writer.getDefaultImageMetadata(type, params);
                String metaFormat = meta.getNativeMetadataFormatName();
                IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree(metaFormat);
                IIOMetadataNode gce = new IIOMetadataNode("GraphicControlExtension");
                gce.setAttribute("disposalMethod", "none");
                gce.setAttribute("userInputFlag", "FALSE");
                gce.setAttribute("transparentColorFlag", "FALSE");
                gce.setAttribute("delayTime", Integer.toString(delayMs / 10));
                gce.setAttribute("transparentColorIndex", "0");
                root.appendChild(gce);

                IIOMetadataNode appExts = new IIOMetadataNode("ApplicationExtensions");
                IIOMetadataNode appExt = new IIOMetadataNode("ApplicationExtension");
                appExt.setAttribute("applicationID", "NETSCAPE");
                appExt.setAttribute("authenticationCode", "2.0");
                appExt.setUserObject(new byte[]{0x1, 0x0, 0x0});
                appExts.appendChild(appExt);
                root.appendChild(appExts);

                meta.setFromTree(metaFormat, root);
                writer.writeToSequence(new IIOImage(frame, null, meta), params);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
    }
}
