import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;

/**
 * Draws the pictures shown for machines that have no photo yet. Nothing is downloaded: each machine is modelled below
 * with simple solids and rendered by a small path tracer.
 *
 *   java scripts/MachinePictures.java src/main/webapp/assets/img/machines [samples] [width] [name...]
 */
public class MachinePictures {
    // ---- materials ---------------------------------------------------------------------------------------------
    record Mat(double r, double g, double b, double rough, boolean metal, double glow, boolean stripes) { }

    static Mat paint(int hex, double rough) { return new Mat(lin(hex >> 16), lin(hex >> 8), lin(hex), rough, false, 0, false); }
    static Mat metal(int hex, double rough) { return new Mat(lin(hex >> 16), lin(hex >> 8), lin(hex), rough, true, 0, false); }
    static Mat glow(int hex, double power) { return new Mat(lin(hex >> 16), lin(hex >> 8), lin(hex), .2, false, power, false); }
    static double lin(int c) { return Math.pow((c & 255) / 255.0, 2.2); }

    static final Mat ORANGE = paint(0xff5a1f, .25), INK = paint(0x22272b, .35), GRAPHITE = paint(0x3b434a, .4),
            ENAMEL = paint(0xe9ecee, .25), GREY = paint(0x9aa3aa, .4), RUBBER = paint(0x17191b, .8),
            STEEL = metal(0xc9ced2, .25), DARK_STEEL = metal(0x7c858c, .35), BRASS = metal(0xd9a441, .25),
            COPPER = metal(0xd98556, .25), CARD = paint(0xb98a5a, .9), CARD_2 = paint(0xc79c6c, .9), TAPE = paint(0xe2c89b, .4),
            WOOD = paint(0xc9a06b, .8), PAPER = paint(0xfafafa, .9), RED = paint(0xd1262f, .2), GREEN = glow(0x35c46a, 1.5),
            AMBER = glow(0xffa51f, 1.6), SCREEN = glow(0x4fb7d8, .9), GLASS = paint(0x10202a, .03),
            STRIPES = new Mat(lin(0xf2), lin(0xb6), lin(0x10), .35, false, 0, true), STUDIO = paint(0xd5dade, 1);

    // ---- solids ------------------------------------------------------------------------------------------------
    interface Shape { double at(double x, double y, double z); }

    static final class Part {
        final double cx, cy, cz, reach;
        final Shape shape;
        final Mat mat;
        double[] m = {1, 0, 0, 0, 1, 0, 0, 0, 1};
        final List<Part> cuts = new ArrayList<>();

        Part(double cx, double cy, double cz, double reach, Shape shape, Mat mat) {
            this.cx = cx; this.cy = cy; this.cz = cz; this.reach = reach; this.shape = shape; this.mat = mat;
        }

        /** Turns the part about its own centre, in world axes. */
        Part rot(char axis, double degrees) {
            double c = Math.cos(Math.toRadians(degrees)), s = Math.sin(Math.toRadians(degrees));
            double[] r = switch (axis) {
                case 'x' -> new double[] {1, 0, 0, 0, c, -s, 0, s, c};
                case 'y' -> new double[] {c, 0, s, 0, 1, 0, -s, 0, c};
                default -> new double[] {c, -s, 0, s, c, 0, 0, 0, 1};
            };
            double[] out = new double[9];
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) for (int k = 0; k < 3; k++) out[3 * i + j] += r[3 * i + k] * m[3 * k + j];
            m = out;
            return this;
        }

        Part minus(Part cut) { cuts.add(cut); return this; }

        double at(double x, double y, double z) {
            x -= cx; y -= cy; z -= cz;
            double d = shape.at(m[0] * x + m[3] * y + m[6] * z, m[1] * x + m[4] * y + m[7] * z, m[2] * x + m[5] * y + m[8] * z);
            for (Part cut : cuts) d = Math.max(d, -cut.at(x + cx, y + cy, z + cz));
            return d;
        }
    }

    static double len(double a, double b) { return Math.sqrt(a * a + b * b); }
    static double len(double a, double b, double c) { return Math.sqrt(a * a + b * b + c * c); }

    /** x, y, z is the centre; the next three values are the full width, height and depth. */
    static Part box(double x, double y, double z, double w, double h, double d, double round, Mat mat) {
        double hx = w / 2 - round, hy = h / 2 - round, hz = d / 2 - round;
        return new Part(x, y, z, len(w, h, d) / 2, (a, b, c) -> {
            double qx = Math.abs(a) - hx, qy = Math.abs(b) - hy, qz = Math.abs(c) - hz;
            return len(Math.max(qx, 0), Math.max(qy, 0), Math.max(qz, 0)) + Math.min(Math.max(qx, Math.max(qy, qz)), 0) - round;
        }, mat);
    }

    static Part cyl(char axis, double x, double y, double z, double radius, double length, double round, Mat mat) {
        double r = radius - round, h = length / 2 - round;
        return new Part(x, y, z, len(radius, length / 2), (a, b, c) -> {
            double along = axis == 'x' ? a : axis == 'y' ? b : c;
            double across = axis == 'x' ? len(b, c) : axis == 'y' ? len(a, c) : len(a, b);
            double qx = across - r, qy = Math.abs(along) - h;
            return Math.min(Math.max(qx, qy), 0) + len(Math.max(qx, 0), Math.max(qy, 0)) - round;
        }, mat);
    }

    static Part ring(char axis, double x, double y, double z, double radius, double thick, Mat mat) {
        return new Part(x, y, z, radius + thick, (a, b, c) -> {
            double along = axis == 'x' ? a : axis == 'y' ? b : c;
            double across = axis == 'x' ? len(b, c) : axis == 'y' ? len(a, c) : len(a, b);
            return len(across - radius, along) - thick;
        }, mat);
    }

    static Part rod(double x1, double y1, double z1, double x2, double y2, double z2, double radius, Mat mat) {
        double dx = (x2 - x1) / 2, dy = (y2 - y1) / 2, dz = (z2 - z1) / 2, l2 = dx * dx + dy * dy + dz * dz;
        return new Part((x1 + x2) / 2, (y1 + y2) / 2, (z1 + z2) / 2, Math.sqrt(l2) + radius, (a, b, c) -> {
            double t = Math.max(-1, Math.min(1, (a * dx + b * dy + c * dz) / l2));
            return len(a - t * dx, b - t * dy, c - t * dz) - radius;
        }, mat);
    }

    // ---- machines ----------------------------------------------------------------------------------------------
    static final class Scene {
        final List<Part> parts = new ArrayList<>();
        double lookX, lookY, lookZ, azimuth, elevation, distance;

        Scene view(double x, double y, double z, double azimuth, double elevation, double distance) {
            lookX = x; lookY = y; lookZ = z; this.azimuth = azimuth; this.elevation = elevation; this.distance = distance;
            return this;
        }

        Scene add(Part... more) { parts.addAll(List.of(more)); return this; }

        /** Rounded tube through the given points. */
        Scene pipe(double radius, Mat mat, double... xyz) {
            for (int i = 0; i + 5 < xyz.length; i += 3) add(rod(xyz[i], xyz[i + 1], xyz[i + 2], xyz[i + 3], xyz[i + 4], xyz[i + 5], radius, mat));
            return this;
        }

        Scene gauge(double x, double y, double z, double r) {
            return add(cyl('z', x, y, z, r, r * .7, .005, DARK_STEEL), cyl('z', x, y, z + r * .34, r * .84, .01, .002, PAPER),
                    box(x + r * .2, y + r * .2, z + r * .42, r * .8, .008, .006, .001, RED).rot('z', 45), cyl('z', x, y, z + r * .42, r * .12, .01, .002, INK));
        }

        Scene wheel(double x, double y, double z, double r, double width) {
            add(cyl('z', x, y, z, r, width, width * .28, RUBBER), cyl('z', x, y, z, r * .6, width * 1.06, .01, ENAMEL),
                    cyl('z', x, y, z, r * .2, width * 1.2, .01, DARK_STEEL));
            for (int k = 0; k < 5; k++) {
                double a = Math.toRadians(72 * k + 18);
                add(cyl('z', x + Math.cos(a) * r * .4, y + Math.sin(a) * r * .4, z, r * .055, width * 1.14, .003, DARK_STEEL));
            }
            return this;
        }

        /** Fan behind a round grille, facing the camera. */
        Scene fan(double x, double y, double z, double r) {
            add(cyl('z', x, y, z - .03, r * .2, .07, .02, GRAPHITE));
            for (int k = 0; k < 5; k++) {
                double a = 72 * k + 12, t = Math.toRadians(a);
                add(box(x + Math.cos(t) * r * .52, y + Math.sin(t) * r * .52, z - .07, r * .74, r * .46, .012, .005, GREY).rot('x', 28).rot('z', a));
            }
            for (int k = 1; k <= 7; k++) add(ring('z', x, y, z + .035, r * k / 7.0, k == 7 ? .014 : .005, INK));
            for (int k = 0; k < 4; k++) {
                double t = Math.toRadians(45 * k);
                add(rod(x - Math.cos(t) * r, y - Math.sin(t) * r, z + .03, x + Math.cos(t) * r, y + Math.sin(t) * r, z + .03, .006, INK));
            }
            return add(cyl('z', x, y, z + .04, r * .17, .02, .008, ORANGE));
        }

        Scene louvres(double x, double y, double z, double w, double h, int count, char side, Mat mat) {
            for (int k = 0; k < count; k++) {
                double at = y - h / 2 + h * (k + .5) / count;
                add(side == 'z' ? box(x, at, z, w, h / count * .62, .03, .006, mat).rot('x', 28) : box(x, at, z, .03, h / count * .62, w, .006, mat).rot('z', -28));
            }
            return this;
        }
    }

    static Scene compressor() {
        Scene s = new Scene().view(0, .72, 0, 24, 13, 5.1);
        s.add(cyl('x', 0, .52, 0, .31, 1.9, .2, ORANGE), cyl('x', -.52, .52, 0, .315, .035, .01, ORANGE), cyl('x', .52, .52, 0, .315, .035, .01, ORANGE));
        s.wheel(-.62, .2, .33, .2, .1).wheel(-.62, .2, -.33, .2, .1);
        s.add(rod(-.62, .2, -.3, -.62, .2, .3, .02, DARK_STEEL), box(-.62, .26, 0, .1, .14, .5, .01, INK));
        s.add(box(.62, .14, .17, .07, .26, .07, .01, INK), box(.62, .14, -.17, .07, .26, .07, .01, INK), cyl('y', .62, .02, .17, .06, .04, .01, RUBBER),
                cyl('y', .62, .02, -.17, .06, .04, .01, RUBBER), box(.62, .25, 0, .09, .06, .42, .01, INK));
        s.add(box(0, .86, 0, 1.3, .035, .42, .01, INK), box(-.45, .83, 0, .08, .07, .36, .01, INK), box(.45, .83, 0, .08, .07, .36, .01, INK));
        // motor
        s.add(cyl('x', .36, 1.06, 0, .165, .46, .03, GRAPHITE), box(.36, .9, 0, .34, .06, .3, .01, GRAPHITE), cyl('x', .62, 1.06, 0, .15, .1, .04, INK),
                box(.36, 1.24, .02, .17, .09, .15, .015, INK));
        for (int k = 0; k < 11; k++) s.add(cyl('x', .2 + .032 * k, 1.06, 0, .183, .011, .003, GRAPHITE));
        // pump: crankcase and two finned cylinders
        s.add(box(-.33, 1, 0, .36, .26, .28, .05, DARK_STEEL), cyl('z', -.33, 1, .15, .09, .05, .01, STEEL));
        for (int side = -1; side <= 1; side += 2) {
            double lean = 20 * side, t = Math.toRadians(lean);
            for (int k = 0; k < 8; k++) {
                double up = .17 + .034 * k;
                s.add(box(-.33 + Math.sin(t) * up * 1.15, 1 + Math.cos(t) * up, 0, .2, .015, .24, .006, STEEL).rot('z', -lean));
            }
            s.add(box(-.33 + Math.sin(t) * .32 * 1.15, 1 + Math.cos(t) * .32, 0, .13, .32, .17, .01, DARK_STEEL).rot('z', -lean),
                    box(-.33 + Math.sin(t) * .47 * 1.15, 1 + Math.cos(t) * .47, 0, .21, .06, .25, .015, INK).rot('z', -lean));
        }
        // belt drive behind a guard
        s.add(ring('z', -.33, 1.02, -.24, .2, .025, INK), cyl('z', .36, 1.06, -.24, .07, .05, .01, INK));
        // air line, gauge, valve and switch
        s.pipe(.016, COPPER, -.1, 1.38, .06, 0, 1.38, .1, .06, 1.3, .2, .06, .9, .24, .02, .78, .2);
        s.add(box(.83, .93, .05, .12, .17, .12, .015, INK), cyl('y', .83, .82, .05, .02, .12, .004, BRASS), box(.83, .99, .115, .05, .03, .02, .005, RED));
        s.add(rod(.83, .85, .05, .83, .85, .19, .016, BRASS)).gauge(.83, .87, .22, .065);
        s.add(rod(.94, .55, 0, 1.06, .55, 0, .022, BRASS), box(1.04, .6, 0, .02, .1, .03, .006, RED));
        s.pipe(.018, INK, -.9, .72, .18, -1.16, .98, .18, -1.16, .98, -.18, -.9, .72, -.18);
        s.add(rod(-1.16, .98, -.13, -1.16, .98, .13, .028, RUBBER), box(.02, .54, .315, .3, .12, .012, .004, ENAMEL));
        return s;
    }

    static Scene conveyor() {
        Scene s = new Scene().view(.05, .62, 0, -31, 16, 7.5);
        double top = .82;
        Part belt = box(0, top, 0, 3.3, .17, .62, .08, RUBBER);
        s.add(belt, cyl('z', -1.56, top, 0, .07, .66, .01, STEEL), cyl('z', 1.56, top, 0, .07, .66, .01, STEEL));
        for (int side = -1; side <= 1; side += 2) {
            s.add(box(0, top - .01, side * .35, 3.36, .15, .045, .01, ORANGE), box(0, top + .2, side * .37, 3.2, .035, .025, .01, STEEL));
            for (int k = 0; k < 5; k++) s.add(box(-1.4 + .7 * k, top + .12, side * .385, .035, .17, .015, .004, DARK_STEEL));
            for (int k = 0; k < 7; k++) s.add(cyl('z', -1.5 + .5 * k, top - .01, side * .375, .022, .02, .004, STEEL));
            for (double x : new double[] {-1.25, 0, 1.25}) {
                s.add(box(x, .38, side * .33, .07, .74, .06, .01, INK), box(x, .02, side * .33, .17, .03, .14, .008, DARK_STEEL));
            }
            s.add(box(0, .26, side * .33, 2.5, .05, .04, .01, INK));
        }
        for (double x : new double[] {-1.25, 0, 1.25}) s.add(box(x, .26, 0, .05, .05, .62, .01, INK));
        for (int k = 0; k < 6; k++) s.add(cyl('z', -1.25 + .5 * k, top - .17, 0, .04, .6, .01, DARK_STEEL));
        double[][] loads = {{-1.05, .42, .3, .4, 6}, {-.12, .36, .36, .36, -8}, {.78, .5, .26, .42, 4}};
        for (double[] b : loads) {
            double y = top + .085 + b[2] / 2;
            s.add(box(b[0], y, 0, b[1], b[2], b[3], .008, b[2] > .3 ? CARD_2 : CARD).rot('y', b[4]),
                    box(b[0], y, 0, b[1] + .004, b[2] + .004, .06, .008, TAPE).rot('y', b[4]));
        }
        // drive motor and control post
        s.add(cyl('z', 1.3, .58, .56, .12, .34, .03, GRAPHITE), box(1.3, .6, .36, .22, .22, .12, .02, INK), cyl('z', 1.3, .58, .74, .11, .05, .02, INK));
        for (int k = 0; k < 8; k++) s.add(cyl('z', 1.3, .58, .46 + .03 * k, .132, .01, .003, GRAPHITE));
        s.add(box(-.62, .5, .5, .05, 1, .05, .01, DARK_STEEL), box(-.62, .02, .5, .2, .03, .2, .008, DARK_STEEL), box(-.62, 1.06, .51, .2, .3, .1, .02, ENAMEL),
                cyl('z', -.62, 1.14, .57, .045, .04, .012, RED), cyl('z', -.66, 1.02, .565, .02, .02, .005, GREEN), cyl('z', -.58, 1.02, .565, .02, .02, .005, INK));
        return s;
    }

    static Scene cooling() {
        Scene s = new Scene().view(.1, .74, 0, 27, 11, 6.1);
        Part body = box(0, .78, 0, 2.1, 1.22, .72, .04, ENAMEL);
        body.minus(cyl('z', -.52, .8, .36, .45, .3, .01, INK)).minus(cyl('z', .44, .8, .36, .45, .3, .01, INK));
        s.add(body, cyl('z', -.52, .8, .17, .449, .05, .01, INK), cyl('z', .44, .8, .17, .449, .05, .01, INK));
        s.fan(-.52, .8, .345, .44).fan(.44, .8, .345, .44);
        s.add(box(0, 1.4, 0, 2.16, .05, .78, .02, GRAPHITE), box(0, .15, 0, 2.12, .06, .74, .015, GRAPHITE));
        for (double x : new double[] {-.8, .8}) s.add(box(x, .06, 0, .22, .12, .84, .015, INK));
        s.louvres(1.055, .8, 0, .54, .9, 14, 'x', GREY);
        s.add(box(.965, .8, .362, .1, 1.02, .012, .004, GREY), box(.965, 1.18, .37, .06, .08, .012, .004, ORANGE));
        // refrigerant lines
        s.pipe(.032, COPPER, 1.03, .34, .29, 1.2, .34, .29, 1.28, .27, .29, 1.28, .05, .29, 1.34, .035, .33, 1.34, .035, .9);
        s.pipe(.045, INK, 1.03, .24, .17, 1.38, .24, .17, 1.45, .17, .17, 1.45, .05, .2, 1.47, .05, .8);
        s.add(cyl('x', 1.07, .34, .29, .05, .06, .01, BRASS), cyl('x', 1.07, .24, .17, .06, .06, .01, BRASS));
        return s;
    }

    static Scene generator() {
        Scene s = new Scene().view(0, .74, 0, 29, 13, 6.3);
        s.add(box(0, .13, 0, 2.4, .2, .98, .02, INK), box(0, .24, 0, 2.3, .03, .94, .01, DARK_STEEL));
        for (double x : new double[] {-.6, .6}) s.add(box(x, .12, .5, .3, .1, .03, .02, RUBBER));
        s.add(box(0, .82, 0, 2.2, 1.14, .9, .07, ORANGE), box(0, 1.4, 0, 2.1, .05, .8, .02, INK));
        // doors with louvres
        for (double x : new double[] {-.66, .02}) {
            s.add(box(x, .8, .45, .62, .92, .03, .012, ORANGE), box(x, .74, .458, .48, .54, .025, .006, INK)).louvres(x, .74, .47, .46, .52, 9, 'z', GRAPHITE);
            s.add(box(x + .25, 1.12, .475, .035, .13, .03, .01, STEEL), cyl('y', x - .3, 1.05, .468, .012, .09, .003, STEEL), cyl('y', x - .3, .5, .468, .012, .09, .003, STEEL));
        }
        // control panel
        s.add(box(.72, .92, .455, .5, .7, .03, .012, ENAMEL), box(.72, 1.1, .474, .36, .2, .02, .008, INK), box(.72, 1.1, .484, .31, .15, .01, .003, SCREEN));
        for (int k = 0; k < 3; k++) s.add(cyl('z', .6 + .12 * k, .9, .478, .03, .03, .008, k == 0 ? GREEN : k == 1 ? AMBER : INK));
        s.add(cyl('z', .72, .72, .485, .055, .05, .014, RED), cyl('z', .72, .72, .47, .075, .015, .003, STRIPES));
        s.add(box(.72, .46, .46, .46, .16, .03, .01, INK), cyl('z', .6, .46, .48, .04, .03, .008, DARK_STEEL), cyl('z', .72, .46, .48, .04, .03, .008, DARK_STEEL),
                cyl('z', .84, .46, .48, .04, .03, .008, DARK_STEEL));
        s.add(box(1.105, .78, 0, .025, .8, .66, .01, INK)).louvres(1.12, .78, 0, .62, .76, 12, 'x', GRAPHITE);
        // exhaust and lifting points
        s.add(cyl('y', -.75, 1.56, -.12, .09, .3, .02, DARK_STEEL), cyl('y', -.75, 1.75, -.12, .055, .16, .01, STEEL), cyl('y', -.75, 1.83, -.12, .075, .02, .008, STEEL).rot('z', 28));
        s.add(ring('z', -.3, 1.46, 0, .06, .018, STEEL), ring('z', .4, 1.46, 0, .06, .018, STEEL), box(0, .3, .46, 2.1, .07, .02, .006, STRIPES));
        return s;
    }

    static Scene forklift() {
        Scene s = new Scene().view(.3, .98, 0, 33, 12, 8);
        s.wheel(.55, .28, .48, .28, .2).wheel(.55, .28, -.48, .28, .2).wheel(-.68, .24, .44, .24, .18).wheel(-.68, .24, -.44, .24, .18);
        // chassis, counterweight, battery cover
        s.add(box(-.05, .42, 0, 1.5, .34, .86, .05, ORANGE), box(-.83, .68, 0, .48, .78, .98, .14, INK), box(-.4, .74, 0, .62, .34, .9, .06, ORANGE),
                box(.38, .62, 0, .42, .05, .8, .012, RUBBER), box(.66, .72, 0, .12, .5, .86, .04, ORANGE), box(.18, .4, .43, .28, .09, .03, .01, INK));
        s.add(box(-1.06, .78, 0, .04, .1, .6, .012, STRIPES), cyl('x', -1.075, 1, .34, .05, .03, .01, RED), cyl('x', -1.075, 1, -.34, .05, .03, .01, RED));
        // seat and controls
        s.add(box(-.35, .97, 0, .5, .13, .5, .05, RUBBER), box(-.6, 1.24, 0, .13, .54, .48, .05, RUBBER).rot('z', 10));
        s.add(rod(.56, .95, 0, .3, 1.16, 0, .025, INK), ring('y', .28, 1.18, 0, .16, .018, RUBBER).rot('z', 38), rod(.14, 1.1, 0, .42, 1.25, 0, .012, RUBBER));
        for (int k = 0; k < 3; k++) s.add(rod(.6, .95, .2 + .07 * k, .56, 1.09, .2 + .07 * k, .01, DARK_STEEL), cyl('y', .56, 1.1, .2 + .07 * k, .02, .04, .012, INK));
        // overhead guard
        for (int side = -1; side <= 1; side += 2) {
            s.pipe(.032, INK, -.82, .98, side * .41, -.66, 2.02, side * .41, .36, 2.06, side * .41, .68, .95, side * .41);
        }
        for (int k = 0; k < 7; k++) s.add(box(-.6 + .155 * k, 2.045 + .006 * k, 0, .035, .035, .82, .01, INK));
        s.add(cyl('y', -.66, 2.12, .3, .045, .1, .02, AMBER), box(.52, 1.86, .47, .06, .1, .1, .02, ENAMEL), box(.52, 1.86, -.47, .06, .1, .1, .02, ENAMEL));
        // mast, carriage and forks
        for (int side = -1; side <= 1; side += 2) {
            s.add(box(.9, 1.13, side * .31, .1, 2.14, .07, .01, GRAPHITE), box(.97, 1.13, side * .235, .07, 2.1, .05, .008, DARK_STEEL),
                    box(1.12, .4, side * .2, .045, .7, .11, .008, STEEL), box(1.62, .075, side * .2, 1.05, .045, .11, .012, STEEL));
        }
        s.add(box(.93, 2.16, 0, .09, .08, .68, .01, GRAPHITE), box(.93, .2, 0, .09, .08, .6, .01, GRAPHITE), cyl('y', .9, 1.1, 0, .04, 1.9, .008, STEEL),
                box(1.07, .34, 0, .05, .09, .84, .01, INK), box(1.07, .68, 0, .05, .09, .84, .01, INK));
        for (int k = -2; k <= 2; k++) s.add(box(1.07, .94, k * .19, .03, .5, .03, .008, INK));
        s.add(box(1.07, 1.19, 0, .035, .04, .8, .01, INK));
        // pallet with load
        for (int k = 0; k < 5; k++) s.add(box(1.62, .215, -.36 + .18 * k, .86, .025, .13, .004, WOOD));
        for (int k = -1; k <= 1; k++) s.add(box(1.62, .15, k * .36, .86, .1, .09, .004, WOOD), box(1.62, .03, k * .36, .86, .025, .1, .004, WOOD));
        s.add(box(1.42, .4, .02, .4, .34, .66, .008, CARD), box(1.84, .4, .02, .4, .34, .66, .008, CARD_2), box(1.62, .72, 0, .46, .28, .46, .008, CARD_2),
                box(1.62, .72, 0, .464, .284, .06, .008, TAPE), box(1.42, .4, .02, .404, .344, .06, .008, TAPE), box(1.84, .4, .02, .404, .344, .06, .008, TAPE));
        return s;
    }

    static Scene printer() {
        Scene s = new Scene().view(0, .7, 0, 27, 15, 4.9);
        for (double x : new double[] {-.42, .42}) for (double z : new double[] {-.3, .3}) s.add(cyl('y', x, .03, z, .045, .06, .012, RUBBER));
        s.add(box(0, .36, 0, 1.06, .6, .82, .03, ENAMEL));
        for (int k = 0; k < 3; k++) {
            double y = .17 + .19 * k;
            s.add(box(0, y, .41, 1, .17, .03, .012, ENAMEL), box(0, y + .045, .428, .32, .03, .012, .005, INK), box(.41, y + .045, .427, .06, .05, .008, .003, k == 1 ? ORANGE : GREY));
        }
        Part body = box(0, .88, 0, 1.1, .46, .86, .04, GRAPHITE);
        body.minus(box(-.1, .95, .25, .82, .26, .9, .02, INK));
        s.add(body, box(-.1, .835, .12, .78, .02, .6, .006, INK).rot('x', 7));
        for (int k = 0; k < 4; k++) s.add(box(-.1 + .006 * k, .865 + .009 * k, .2 + .008 * k, .44, .005, .4, .001, PAPER).rot('x', 7).rot('y', 2 * k - 3));
        s.add(box(0, 1.14, -.01, 1.1, .08, .84, .025, ENAMEL), box(0, 1.23, -.04, 1.02, .11, .74, .04, GRAPHITE), box(-.18, 1.31, -.06, .56, .05, .5, .015, INK),
                box(-.3, 1.37, -.06, .6, .02, .42, .006, GREY).rot('z', 14));
        s.add(box(-.3, 1.385, -.06, .5, .006, .32, .001, PAPER).rot('z', 14));
        // tilted touch panel
        s.add(box(.3, 1.17, .47, .46, .03, .26, .012, INK).rot('x', 32), box(.25, 1.184, .478, .28, .012, .18, .003, SCREEN).rot('x', 32),
                cyl('y', .46, 1.195, .45, .022, .02, .005, GREEN).rot('x', 32), cyl('y', .46, 1.155, .512, .022, .02, .005, ENAMEL).rot('x', 32));
        s.add(box(.62, .8, .02, .2, .03, .5, .01, GREY).rot('z', 18), box(.47, .95, .432, .1, .22, .01, .004, ORANGE), cyl('z', .47, .72, .43, .018, .02, .005, GREEN));
        return s;
    }

    /** For every other type: an enclosed workshop machine. */
    static Scene machine() {
        Scene s = new Scene().view(0, 1.08, 0, 27, 11, 7.1);
        s.add(box(0, .07, 0, 2.1, .14, 1.06, .02, INK));
        Part body = box(0, .98, 0, 2.2, 1.72, 1.1, .06, ENAMEL);
        body.minus(box(-.3, 1.2, .55, 1.2, .84, .7, .03, INK));
        s.add(body, box(-.3, 1.2, .22, 1.19, .83, .04, .01, GRAPHITE), box(0, .34, .545, 2.1, .34, .03, .012, GRAPHITE), box(0, 1.87, 0, 2.1, .07, 1, .02, GRAPHITE));
        // spindle, table and part being machined
        s.add(box(-.3, 1.48, .38, .3, .24, .22, .03, DARK_STEEL), cyl('y', -.3, 1.31, .4, .08, .16, .012, STEEL), cyl('y', -.3, 1.19, .4, .025, .14, .004, BRASS),
                box(-.3, .88, .38, 1, .08, .28, .01, STEEL), box(-.3, 1, .4, .36, .16, .2, .01, COPPER), box(-.56, .96, .4, .08, .1, .22, .008, INK), box(-.04, .96, .4, .08, .1, .22, .008, INK));
        s.add(box(-.3, 1.585, .5, 1, .03, .04, .008, glow(0xffffff, 2.2)));
        // sliding door frame
        s.add(box(.32, 1.2, .56, .035, .88, .05, .01, ORANGE), box(-.92, 1.2, .56, .035, .88, .05, .01, ORANGE), box(-.3, 1.64, .56, 1.26, .035, .05, .01, ORANGE),
                box(-.3, .77, .56, 1.26, .035, .05, .01, ORANGE), box(.25, 1.2, .6, .03, .34, .04, .012, INK));
        // control panel
        s.add(box(.73, 1.25, .58, .54, .8, .1, .03, INK), box(.73, 1.42, .632, .44, .3, .012, .004, SCREEN));
        for (int r = 0; r < 2; r++) for (int k = 0; k < 4; k++) s.add(cyl('z', .58 + .1 * k, 1.17 - .09 * r, .635, .026, .02, .006, r == 0 && k == 0 ? GREEN : GREY));
        s.add(cyl('z', .86, .95, .65, .048, .05, .014, RED), cyl('z', .64, .95, .645, .05, .03, .008, DARK_STEEL));
        s.louvres(.72, .55, .56, .5, .2, 5, 'z', GREY).louvres(1.11, 1.1, 0, .6, .8, 11, 'x', GREY);
        s.add(box(-.4, .53, .556, .7, .04, .012, .004, ORANGE));
        // signal tower
        s.add(cyl('y', .8, 1.98, -.1, .022, .18, .004, STEEL), cyl('y', .8, 2.1, -.1, .05, .08, .01, GREEN), cyl('y', .8, 2.185, -.1, .05, .08, .01, paint(0xc98a1b, .2)),
                cyl('y', .8, 2.27, -.1, .05, .08, .01, paint(0x9b1e25, .2)), cyl('y', .8, 2.32, -.1, .052, .02, .006, INK));
        return s;
    }

    // ---- path tracer -------------------------------------------------------------------------------------------
    static final double[][] LIGHTS = { // centre, half side x, half side z (facing down and slightly in), power
            {-3.2, 5.6, 3.4, 1.7, 1.3, 17}, {4.6, 4.4, 2.2, .8, 1.6, 8}};
    static final Part FLOOR = new Part(0, 0, 0, 1e9, (x, y, z) -> {
        double wall = z + 4.6, k = 3.2, h = Math.max(k - Math.abs(y - wall), 0) / k;
        return Math.min(y, wall) - h * h * k * .25;
    }, STUDIO);

    static final class Tracer {
        final Part[] parts;
        final Part[] near;
        final SplittableRandom random;
        Part hit;

        Tracer(Scene scene, long seed) {
            parts = scene.parts.toArray(Part[]::new);
            near = new Part[parts.length + 1];
            random = new SplittableRandom(seed);
        }

        /** Distance to the first surface, or -1. Only parts whose bounding sphere is crossed by the ray are marched. */
        double march(double ox, double oy, double oz, double dx, double dy, double dz, double max) {
            int n = 0;
            near[n++] = FLOOR;
            for (Part p : parts) {
                double x = p.cx - ox, y = p.cy - oy, z = p.cz - oz, along = x * dx + y * dy + z * dz, off = x * x + y * y + z * z - along * along;
                double r = p.reach + .002;
                if (off < r * r && along > -r && along < max + r) near[n++] = p;
            }
            double t = 0;
            for (int i = 0; i < 260 && t < max; i++) {
                double x = ox + dx * t, y = oy + dy * t, z = oz + dz * t, best = 1e9;
                for (int k = 0; k < n; k++) {
                    Part p = near[k];
                    if (k > 0 && len(x - p.cx, y - p.cy, z - p.cz) - p.reach > best) continue;
                    double d = p.at(x, y, z);
                    if (d < best) { best = d; hit = p; }
                }
                if (best < .0004) return t;
                t += best * .95;
            }
            return -1;
        }

        double[] sample(double ox, double oy, double oz, double dx, double dy, double dz) {
            double[] out = new double[3];
            double tr = 1, tg = 1, tb = 1;
            boolean mirror = false;
            for (int depth = 0; depth < 5; depth++) {
                double t = march(ox, oy, oz, dx, dy, dz, 30);
                if (mirror) { // softboxes seen in reflections
                    for (double[] l : LIGHTS) {
                        double tl = (l[1] - oy) / dy;
                        if (tl > 0 && (t < 0 || tl < t) && Math.abs(ox + dx * tl - l[0]) < l[3] && Math.abs(oz + dz * tl - l[2]) < l[4]) {
                            out[0] += tr * l[5] * .55; out[1] += tg * l[5] * .55; out[2] += tb * l[5] * .55;
                            return out;
                        }
                    }
                }
                if (t < 0) {
                    double sky = .62 + .5 * Math.max(dy, 0);
                    out[0] += tr * sky * .97; out[1] += tg * sky; out[2] += tb * sky * 1.04;
                    return out;
                }
                Part p = hit;
                double x = ox + dx * t, y = oy + dy * t, z = oz + dz * t, e = .0005;
                double a = p.at(x + e, y - e, z - e), b = p.at(x - e, y - e, z + e), c = p.at(x - e, y + e, z - e), d = p.at(x + e, y + e, z + e);
                double nx = a - b - c + d, ny = -a - b + c + d, nz = -a + b - c + d, nl = 1 / Math.max(1e-12, len(nx, ny, nz));
                nx *= nl; ny *= nl; nz *= nl;
                Mat m = p.mat;
                double mr = m.r, mg = m.g, mb = m.b;
                if (m.stripes && Math.floorMod((int) Math.floor((x + y + z * .3) * 11), 2) == 0) mr = mg = mb = .012;
                if (m.glow > 0) {
                    out[0] += tr * mr * m.glow; out[1] += tg * mg * m.glow; out[2] += tb * mb * m.glow;
                }
                x += nx * .0015; y += ny * .0015; z += nz * .0015;
                double cos = Math.max(0, -(dx * nx + dy * ny + dz * nz)), f = Math.pow(1 - cos, 5);
                double gloss = m.metal ? 1 : (.04 + .96 * f) * (1 - m.rough * .75);
                if (random.nextDouble() < gloss) {
                    double k = 2 * (dx * nx + dy * ny + dz * nz), rr = m.rough * m.rough;
                    double[] s = ball();
                    dx = dx - k * nx + s[0] * rr; dy = dy - k * ny + s[1] * rr; dz = dz - k * nz + s[2] * rr;
                    if (m.metal) { tr *= mr; tg *= mg; tb *= mb; }
                    mirror = true;
                } else {
                    tr *= mr; tg *= mg; tb *= mb;
                    for (double[] l : LIGHTS) {
                        double lx = l[0] + (2 * random.nextDouble() - 1) * l[3] - x, ly = l[1] - y, lz = l[2] + (2 * random.nextDouble() - 1) * l[4] - z;
                        double dist = len(lx, ly, lz);
                        lx /= dist; ly /= dist; lz /= dist;
                        double facing = lx * nx + ly * ny + lz * nz;
                        if (facing <= 0 || ly <= 0 || march(x, y, z, lx, ly, lz, dist - .01) >= 0) continue;
                        double g = facing * ly * 4 * l[3] * l[4] / (dist * dist) * l[5] / Math.PI;
                        out[0] += tr * g; out[1] += tg * g; out[2] += tb * g;
                    }
                    double[] s = ball();
                    double sl = Math.max(1e-9, len(s[0], s[1], s[2]));
                    dx = nx + s[0] / sl; dy = ny + s[1] / sl; dz = nz + s[2] / sl;
                    mirror = false;
                }
                double l = len(dx, dy, dz);
                dx /= l; dy /= l; dz /= l;
                if (dx * nx + dy * ny + dz * nz <= 0) return out;
                ox = x; oy = y; oz = z;
            }
            return out;
        }

        double[] ball() {
            while (true) {
                double x = 2 * random.nextDouble() - 1, y = 2 * random.nextDouble() - 1, z = 2 * random.nextDouble() - 1;
                if (x * x + y * y + z * z < 1) return new double[] {x, y, z};
            }
        }
    }

    static int tone(double v) {
        v *= .78;
        v = v * (2.51 * v + .03) / (v * (2.43 * v + .59) + .14); // filmic curve
        return (int) Math.round(255 * Math.pow(Math.max(0, Math.min(1, v)), 1 / 2.2));
    }

    static BufferedImage render(Scene s, int width, int samples) {
        int height = width * 3 / 4;
        double az = Math.toRadians(s.azimuth), el = Math.toRadians(s.elevation), zoom = Math.tan(Math.toRadians(13.5));
        double fx = -Math.sin(az) * Math.cos(el), fy = -Math.sin(el), fz = -Math.cos(az) * Math.cos(el);
        double ex = s.lookX - fx * s.distance, ey = s.lookY - fy * s.distance, ez = s.lookZ - fz * s.distance;
        double rx = Math.cos(az), rz = -Math.sin(az);
        double upX = -Math.sin(az) * Math.sin(el), upY = Math.cos(el), upZ = -Math.cos(az) * Math.sin(el);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        IntStream.range(0, height).parallel().forEach(row -> {
            Tracer tracer = new Tracer(s, 7919L * row + 17);
            for (int col = 0; col < width; col++) {
                double r = 0, g = 0, b = 0;
                for (int k = 0; k < samples; k++) {
                    double px = (2 * (col + tracer.random.nextDouble()) / width - 1) * zoom * 4 / 3, py = (1 - 2 * (row + tracer.random.nextDouble()) / height) * zoom;
                    double dx = fx + rx * px + upX * py, dy = fy + upY * py, dz = fz + rz * px + upZ * py, l = len(dx, dy, dz);
                    double[] c = tracer.sample(ex, ey, ez, dx / l, dy / l, dz / l);
                    r += Math.min(c[0], 5); g += Math.min(c[1], 5); b += Math.min(c[2], 5);
                }
                image.setRGB(col, row, tone(r / samples) << 16 | tone(g / samples) << 8 | tone(b / samples));
            }
        });
        return image;
    }

    static void save(BufferedImage image, Path file) throws Exception {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam options = writer.getDefaultWriteParam();
        options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        options.setCompressionQuality(.86f);
        Files.deleteIfExists(file);
        try (var out = ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(out);
            writer.write(null, new IIOImage(image, null, null), options);
        }
        writer.dispose();
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        Path folder = Files.createDirectories(Path.of(args[0]));
        int samples = args.length > 1 ? Integer.parseInt(args[1]) : 160, width = args.length > 2 ? Integer.parseInt(args[2]) : 1040;
        List<String> only = List.of(args).subList(Math.min(3, args.length), args.length);
        record Job(String name, Scene scene) { }
        for (Job job : List.of(new Job("compressor", compressor()), new Job("conveyor", conveyor()), new Job("cooling", cooling()), new Job("generator", generator()),
                new Job("forklift", forklift()), new Job("printer", printer()), new Job("machine", machine()))) {
            if (!only.isEmpty() && !only.contains(job.name)) continue;
            long start = System.nanoTime();
            save(render(job.scene, width, samples), folder.resolve(job.name + ".jpg"));
            System.out.printf("%s: %d parts, %.1f s%n", job.name, job.scene.parts.size(), (System.nanoTime() - start) / 1e9);
        }
    }
}
