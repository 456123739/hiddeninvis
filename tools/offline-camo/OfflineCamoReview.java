import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * Dependency-free, headless visual review for the optical-camouflage shader.
 *
 * It uses real Minecraft captures: a visible player supplies the silhouette, and a FULL-mode capture
 * (or an inpainted striped wall) supplies the clean background. No Minecraft startup is needed.
 */
public final class OfflineCamoReview {
    private static final int W = 854, H = 440;

    private record Scene(String name, int[] background, float[] mask, int width, int height,
                         int x0, int y0, int x1, int y1) {}

    private static final class Params {
        String name;
        double strength = 0.012;
        double softness = 10;
        double opacity = 1.0;
        double edgeBias = 0.70;
        double fineAmount = 0.35;
        boolean old;
        boolean sine;

        Params(String name) { this.name = name; }
        Params old() { old = true; sine = true; return this; }
        Params sine() { sine = true; return this; }
        Params strength(double v) { strength = v; return this; }
        Params softness(double v) { softness = v; return this; }
        Params edge(double v) { edgeBias = v; return this; }
        Params fine(double v) { fineAmount = v; return this; }
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "/tmp/camo-review");
        out.mkdirs();
        Scene stripes = stripesScene();
        Scene night = nightScene();
        Scene flat = flatScene(stripes);

        Params[] candidates = {
                new Params("1 current").old(),
                new Params("2 mask+sine").sine(),
                new Params("3 gaussian 025").strength(0.025).edge(0.35),
                new Params("4 gaussian 040").strength(0.040).edge(0.35),
                new Params("5 rim 040").strength(0.040).edge(0.65),
                new Params("6 final 030").strength(0.030).edge(0.45).softness(14)
        };

        for (Scene scene : candidates.length == 0 ? new Scene[0] : new Scene[]{stripes, night, flat}) {
            for (Params p : candidates) {
                BufferedImage rendered = render(scene, p);
                ImageIO.write(rendered, "png", new File(out, scene.name + "-" + p.name.replace(' ', '_') + ".png"));
            }
        }

        int cw = 300, ch = 330, label = 30;
        BufferedImage sheet = new BufferedImage(cw * candidates.length, (ch + label) * 3,
                BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 15));
        Scene[] scenes = {stripes, night, flat};
        String[] sceneNames = {"Stripes / refraction", "Natural / integration", "Flat / no residue"};
        for (int row = 0; row < scenes.length; row++) {
            Scene scene = scenes[row];
            for (int col = 0; col < candidates.length; col++) {
                BufferedImage rendered = render(scene, candidates[col]);
                BufferedImage crop = cropEffect(scene, rendered, cw, ch);
                int x = col * cw, y = row * (ch + label);
                g.drawImage(crop, x, y + label, null);
                g.setColor(new Color(20, 23, 28));
                g.fillRect(x, y, cw, label);
                g.setColor(Color.WHITE);
                g.drawString((col == 0 ? sceneNames[row] + " | " : "") + candidates[col].name,
                        x + 7, y + 20);
            }
        }
        g.dispose();
        ImageIO.write(sheet, "png", new File(out, "contact-sheet.png"));
        ImageIO.write(maskImage(stripes), "png", new File(out, "stripes-mask.png"));
        ImageIO.write(maskImage(night), "png", new File(out, "night-mask.png"));
        System.out.println(new File(out, "contact-sheet.png"));
    }

    private static Scene stripesScene() throws Exception {
        BufferedImage source = ImageIO.read(new File("/tmp/h_a.png"));
        if (source.getWidth() != W || source.getHeight() != H) {
            source = ImageIO.read(new File("/home/admin/NS/hiddeninvis-1201/docs/previews/00-visible-player.png"));
        }
        int[] visible = rgb(source);
        int[] bg = visible.clone();
        // Rebuild the entire wall from its clean upper row plus the vertical lighting gradient of a
        // clean reference column. This avoids copying any part of the player into the clean plate.
        int referenceX = 300, referenceY = 180;
        for (int y = 0; y < 320; y++) {
            int reference = visible[y * W + referenceX];
            int referenceTop = visible[referenceY * W + referenceX];
            for (int x = 0; x < W; x++) {
                int top = visible[referenceY * W + x];
                int r = clamp(((top >>> 16) & 255) + ((reference >>> 16) & 255) - ((referenceTop >>> 16) & 255));
                int g = clamp(((top >>> 8) & 255) + ((reference >>> 8) & 255) - ((referenceTop >>> 8) & 255));
                int b = clamp((top & 255) + (reference & 255) - (referenceTop & 255));
                bg[y * W + x] = (r << 16) | (g << 8) | b;
            }
        }
        // Remove the feet from a temporary plate first, then shift the whole grass patch. Doing it
        // in this order prevents a shifted duplicate of the legs appearing elsewhere in the review.
        int[] cleanGrass = visible.clone();
        for (int y = 315; y < 420; y++) for (int x = 350; x < 510; x++) {
            int sx = x < 427 ? x + 160 : x - 160;
            cleanGrass[y * W + x] = visible[y * W + sx];
        }
        for (int y = 320; y < H; y++) for (int x = 0; x < W; x++) {
            bg[y * W + x] = cleanGrass[y * W + ((x + 160) % W)];
        }
        float[] difference = differenceMask(visible, bg, W, H, 365, 190, 495, 410, 24);
        float[] mask = fillAndLargest(difference, W, H, 365, 190, 495, 410);
        return new Scene("stripes", bg, mask, W, H, 360, 160, 500, 420);
    }

    private static Scene nightScene() throws Exception {
        String root = "/home/admin/NS/hiddeninvis-1201/docs/verification/png/";
        BufferedImage visibleImage = ImageIO.read(new File(root + "01-vanilla-baseline.png"));
        BufferedImage backgroundImage = ImageIO.read(new File(root + "02-full-mode.png"));
        int w = visibleImage.getWidth(), h = visibleImage.getHeight();
        int[] visible = rgb(visibleImage), bg = rgb(backgroundImage);
        // Brighten only the review plate: the original capture is a night scene and small warps are
        // otherwise impossible to judge on a contact sheet.
        for (int i = 0; i < bg.length; i++) {
            int r = Math.min(255, ((bg[i] >>> 16) & 255) * 2);
            int g = Math.min(255, ((bg[i] >>> 8) & 255) * 2);
            int b = Math.min(255, (bg[i] & 255) * 2);
            bg[i] = (r << 16) | (g << 8) | b;
        }
        float[] difference = differenceMask(visible, bg, w, h, 540, 285, 735, 600, 24);
        float[] mask = fillAndLargest(difference, w, h, 540, 285, 735, 600);
        return new Scene("night", bg, mask, w, h, 530, 270, 745, 610);
    }

    private static Scene flatScene(Scene base) {
        int[] bg = new int[base.background.length];
        for (int y = 0; y < base.height; y++) {
            for (int x = 0; x < base.width; x++) {
                int v = 118 + (int) (10.0 * y / base.height);
                bg[y * base.width + x] = (v << 16) | ((v + 3) << 8) | (v + 6);
            }
        }
        return new Scene("flat", bg, base.mask, base.width, base.height,
                base.x0, base.y0, base.x1, base.y1);
    }

    private static int[] rgb(BufferedImage image) {
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    private static float[] differenceMask(int[] visible, int[] bg, int w, int h,
                                          int x0, int y0, int x1, int y1, int threshold) {
        float[] mask = new float[w * h];
        for (int y = y0; y < Math.min(h, y1); y++) {
            for (int x = x0; x < Math.min(w, x1); x++) {
                int i = y * w + x, a = visible[i], b = bg[i];
                int dr = Math.abs(((a >>> 16) & 255) - ((b >>> 16) & 255));
                int dg = Math.abs(((a >>> 8) & 255) - ((b >>> 8) & 255));
                int db = Math.abs((a & 255) - (b & 255));
                if (Math.max(dr, Math.max(dg, db)) > threshold) mask[i] = 1;
            }
        }
        return mask;
    }

    /** Keeps the central component and fills enclosed holes, producing a solid silhouette. */
    private static float[] fillAndLargest(float[] input, int w, int h,
                                          int x0, int y0, int x1, int y1) {
        int bw = x1 - x0, bh = y1 - y0;
        int[] labels = new int[bw * bh];
        int[] sizes = new int[bw * bh + 1];
        int next = 0;
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                int p = y * bw + x;
                if (labels[p] != 0 || input[(y + y0) * w + x + x0] == 0) continue;
                int label = ++next, count = 0;
                labels[p] = label;
                queue.add(p);
                while (!queue.isEmpty()) {
                    int q = queue.remove(), qx = q % bw, qy = q / bw;
                    count++;
                    for (int d = 0; d < 4; d++) {
                        int nx = qx + (d == 0 ? 1 : d == 1 ? -1 : 0);
                        int ny = qy + (d == 2 ? 1 : d == 3 ? -1 : 0);
                        if (nx < 0 || ny < 0 || nx >= bw || ny >= bh) continue;
                        int n = ny * bw + nx;
                        if (labels[n] == 0 && input[(ny + y0) * w + nx + x0] != 0) {
                            labels[n] = label;
                            queue.add(n);
                        }
                    }
                }
                sizes[label] = count;
            }
        }
        int best = 1;
        for (int i = 1; i <= next; i++) if (sizes[i] > sizes[best]) best = i;
        float[] mask = new float[w * h];
        for (int y = 0; y < bh; y++) {
            for (int x = 0; x < bw; x++) {
                if (labels[y * bw + x] == best) mask[(y + y0) * w + x + x0] = 1;
            }
        }
        // Fill holes in the selected component's bounding box.
        int minX = bw, minY = bh, maxX = 0, maxY = 0;
        for (int y = 0; y < bh; y++) for (int x = 0; x < bw; x++) {
            if (labels[y * bw + x] == best) {
                minX = Math.min(minX, x); maxX = Math.max(maxX, x);
                minY = Math.min(minY, y); maxY = Math.max(maxY, y);
            }
        }
        for (int y = minY + 1; y < maxY; y++) {
            boolean inside = false;
            for (int x = minX + 1; x < maxX; x++) {
                int p = y * bw + x;
                if (labels[p] == best) inside = true;
                else if (inside && labels[p - 1] == best) {
                    // Do nothing at the immediate right boundary.
                } else if (inside && mask[(y + y0) * w + x + x0] == 0) {
                    boolean right = false;
                    for (int rx = x + 1; rx <= maxX; rx++) if (labels[y * bw + rx] == best) { right = true; break; }
                    if (right) mask[(y + y0) * w + x + x0] = 1;
                }
            }
        }
        return mask;
    }

    private static BufferedImage render(Scene s, Params p) {
        int w = s.width, h = s.height;
        int[] out = s.background.clone();
        int[] bounds = maskBounds(s);
        int pad = (int) Math.ceil(p.softness * 2 + p.strength * h + 4);
        int x0 = Math.max(0, bounds[0] - pad), x1 = Math.min(w, bounds[2] + pad);
        int y0 = Math.max(0, bounds[1] - pad), y1 = Math.min(h, bounds[3] + pad);
        double time = 2.35;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int i = y * w + x;
                double alpha, ox, oy;
                if (p.old) {
                    double raw = sample(s.mask, w, h, x + 0.5, y + 0.5);
                    if (raw < 0.5) continue;
                    double dx = Math.min(x - bounds[0], bounds[2] - x);
                    double dy = Math.min(y - bounds[1], bounds[3] - y);
                    alpha = smoothstep(0, p.softness, Math.min(dx, dy));
                    double[] warp = sineWarp(x, y, w, h, time);
                    ox = warp[0] * p.strength * fade(alpha) * w;
                    oy = warp[1] * p.strength * fade(alpha) * h;
                    int base = s.background[i], sampled = sampleRgb(s.background, w, h, x + ox, y + oy);
                    // Old chromatic split and cool sheen.
                    int red = (sampleRgb(s.background, w, h, x + ox * 1.07, y + oy * 1.07) >>> 16) & 255;
                    int green = (sampled >>> 8) & 255;
                    int blue = sampleRgb(s.background, w, h, x + ox * 0.93, y + oy * 0.93) & 255;
                    double sheen = (0.5 + 0.5 * Math.sin(time * 2.6 + (1.0 - (double) y / h) * 173.0)) * 0.012 * 255;
                    int rr = clamp((red * 0.993 + sheen * 0.6));
                    int gg = clamp((green * 1.0 + sheen * 0.85));
                    int bb = clamp((blue * 1.019 + sheen));
                    out[i] = blend(base, (rr << 16) | (gg << 8) | bb, alpha * p.opacity);
                    continue;
                }

                double blurred = blurMask(s, w, h, x + 0.5, y + 0.5, p.softness);
                alpha = smoothstep(0.03, 0.97, blurred) * p.opacity;
                if (alpha < 0.002) continue;
                double edge = 1.0 - smoothstep(0.20, 0.90, blurred);
                double profile = (1.0 - p.edgeBias) + p.edgeBias * edge;
                double[] warp = p.sine ? sineWarp(x, y, w, h, time) : noiseWarp(x, y, time, p.fineAmount);
                double magnitude = p.strength * h * profile;
                ox = warp[0] * magnitude * 0.70;
                oy = warp[1] * magnitude;
                int sampled = sampleRgb(s.background, w, h, x + ox, y - oy); // y down, noise flows up
                out[i] = blend(s.background[i], sampled, alpha);
            }
        }
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, w, h, out, 0, w);
        return image;
    }

    private static double fade(double x) { return x * x * (3 - 2 * x); }

    private static double[] sineWarp(int x, int y, int w, int h, double t) {
        double u = (x + 0.5) / w, v = 1.0 - (y + 0.5) / h;
        double slowY = Math.sin(v * 34 - t * 1.4);
        double slowX = Math.sin(u * 21 - t * 0.9);
        double fastA = Math.sin(v * 132 - t * 2.4 + u * 14);
        double fastB = Math.sin(v * 88 + t * 1.7 - u * 11 + 1.7);
        return new double[]{slowX * 0.35 + fastA * 0.75, slowY * 0.55 + fastB * 0.80};
    }

    private static double[] noiseWarp(int x, int y, double time, double fineAmount) {
        double flowY = time * 18.0;
        double coarseAmount = 1.0 - fineAmount;
        double nx = coarseAmount * noise(x / 76.0 + 3.1, (y + flowY) / 76.0 + 7.7)
                + fineAmount * noise(x / 27.0 + 17.3, (y + flowY * 1.55) / 27.0 + 1.9);
        double ny = coarseAmount * noise(x / 76.0 + 31.4, (y + flowY) / 76.0 + 19.2)
                + fineAmount * noise(x / 27.0 + 5.6, (y + flowY * 1.55) / 27.0 + 27.8);
        // Value noise spends most of its time around 0.5; normalise it so the configured strength
        // corresponds to a useful displacement instead of a barely visible wobble.
        return new double[]{(nx - 0.5) * 4.4, (ny - 0.5) * 4.4};
    }

    private static double noise(double x, double y) {
        double ix = Math.floor(x), iy = Math.floor(y), fx = x - ix, fy = y - iy;
        double ux = fx * fx * (3 - 2 * fx), uy = fy * fy * (3 - 2 * fy);
        double a = hash(ix, iy), b = hash(ix + 1, iy), c = hash(ix, iy + 1), d = hash(ix + 1, iy + 1);
        return lerp(lerp(a, b, ux), lerp(c, d, ux), uy);
    }

    private static double hash(double x, double y) {
        double px = fract(x * 0.1031), py = fract(y * 0.1031), pz = fract(x * 0.1031);
        double dot = px * (py + 33.33) + py * (pz + 33.33) + pz * (px + 33.33);
        px += dot; py += dot; pz += dot;
        return fract((px + py) * pz);
    }

    private static double fract(double x) { return x - Math.floor(x); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }
    private static double smoothstep(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static final java.util.Map<String, float[]> BLUR_CACHE = new java.util.HashMap<>();
    private static final double[] GAUSSIAN = {0.016216, 0.054054, 0.121621, 0.194621, 0.227028,
            0.194621, 0.121621, 0.054054, 0.016216};

    /** Exact separable Gaussian, matching the horizontal pass plus vertical composite in the mod. */
    private static double blurMask(Scene scene, int w, int h, double x, double y, double softness) {
        String key = System.identityHashCode(scene) + ":" + softness;
        float[] blurred = BLUR_CACHE.computeIfAbsent(key, ignored -> {
            float[] temp = new float[w * h], output = new float[w * h];
            double step = softness * 0.225;
            for (int yy = 0; yy < h; yy++) for (int xx = 0; xx < w; xx++) {
                double sum = 0;
                for (int k = -4; k <= 4; k++) sum += sample(scene.mask, w, h,
                        xx + 0.5 + k * step, yy + 0.5) * GAUSSIAN[k + 4];
                temp[yy * w + xx] = (float) sum;
            }
            for (int yy = 0; yy < h; yy++) for (int xx = 0; xx < w; xx++) {
                double sum = 0;
                for (int k = -4; k <= 4; k++) sum += sample(temp, w, h,
                        xx + 0.5, yy + 0.5 + k * step) * GAUSSIAN[k + 4];
                output[yy * w + xx] = (float) sum;
            }
            return output;
        });
        return sample(blurred, w, h, x, y);
    }

    private static double sample(float[] data, int w, int h, double x, double y) {
        x = Math.max(0, Math.min(w - 1.001, x - 0.5));
        y = Math.max(0, Math.min(h - 1.001, y - 0.5));
        int ix = (int) x, iy = (int) y;
        double fx = x - ix, fy = y - iy;
        double a = data[iy * w + ix], b = data[iy * w + ix + 1];
        double c = data[(iy + 1) * w + ix], d = data[(iy + 1) * w + ix + 1];
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fy);
    }

    private static int sampleRgb(int[] data, int w, int h, double x, double y) {
        x = Math.max(0, Math.min(w - 1.001, x));
        y = Math.max(0, Math.min(h - 1.001, y));
        int ix = (int) x, iy = (int) y;
        double fx = x - ix, fy = y - iy;
        int a = data[iy * w + ix], b = data[iy * w + ix + 1];
        int c = data[(iy + 1) * w + ix], d = data[(iy + 1) * w + ix + 1];
        int r = clamp(lerp(lerp((a >>> 16) & 255, (b >>> 16) & 255, fx),
                lerp((c >>> 16) & 255, (d >>> 16) & 255, fx), fy));
        int g = clamp(lerp(lerp((a >>> 8) & 255, (b >>> 8) & 255, fx),
                lerp((c >>> 8) & 255, (d >>> 8) & 255, fx), fy));
        int bl = clamp(lerp(lerp(a & 255, b & 255, fx), lerp(c & 255, d & 255, fx), fy));
        return (r << 16) | (g << 8) | bl;
    }

    private static int blend(int background, int foreground, double alpha) {
        alpha = Math.max(0, Math.min(1, alpha));
        int r = clamp(lerp((background >>> 16) & 255, (foreground >>> 16) & 255, alpha));
        int g = clamp(lerp((background >>> 8) & 255, (foreground >>> 8) & 255, alpha));
        int b = clamp(lerp(background & 255, foreground & 255, alpha));
        return (r << 16) | (g << 8) | b;
    }

    private static int clamp(double x) { return (int) Math.round(Math.max(0, Math.min(255, x))); }

    private static int[] maskBounds(Scene s) {
        int minX = s.width, minY = s.height, maxX = 0, maxY = 0;
        for (int y = 0; y < s.height; y++) for (int x = 0; x < s.width; x++) {
            if (s.mask[y * s.width + x] > 0) {
                minX = Math.min(minX, x); minY = Math.min(minY, y);
                maxX = Math.max(maxX, x + 1); maxY = Math.max(maxY, y + 1);
            }
        }
        return new int[]{minX, minY, maxX, maxY};
    }

    private static BufferedImage cropEffect(Scene s, BufferedImage image, int cw, int ch) {
        int[] b = maskBounds(s);
        int cx = (b[0] + b[2]) / 2, cy = (b[1] + b[3]) / 2;
        int cropW = Math.min(image.getWidth(), 200), cropH = Math.min(image.getHeight(), 300);
        int x = Math.max(0, Math.min(image.getWidth() - cropW, cx - cropW / 2));
        int y = Math.max(0, Math.min(image.getHeight() - cropH, cy - cropH / 2));
        BufferedImage result = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image.getSubimage(x, y, cropW, cropH), 0, 0, cw, ch, null);
        g.dispose();
        return result;
    }

    private static BufferedImage maskImage(Scene s) {
        BufferedImage image = new BufferedImage(s.width, s.height, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < s.mask.length; i++) {
            int v = (int) (s.mask[i] * 255);
            image.setRGB(i % s.width, i / s.width, (v << 16) | (v << 8) | v);
        }
        return image;
    }
}
