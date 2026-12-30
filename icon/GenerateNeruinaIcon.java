import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageOutputStream;
import java.awt.image.BufferedImage;
import java.awt.image.DataBuffer;
import java.awt.image.IndexColorModel;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

public class GenerateNeruinaIcon {
    static final String[] WORD = {
            "##....## ##### ######. ##...## #### ##....## .#####.",
            "##....## ##### ####### ##...## #### ##....## #######",
            "###...## ##... ##...## ##...## .##. ###...## ##...##",
            "####..## ##... ##...## ##...## .##. ####..## ##...##",
            "#####.## ####. ####### ##...## .##. #####.## #######",
            "##.##### ####. ######. ##...## .##. ##.##### #######",
            "##..#### ##... ##.##.. ##...## .##. ##..#### ##...##",
            "##...### ##... ##..##. ##...## .##. ##...### ##...##",
            "##....## ##### ##..### ####### #### ##....## ##...##",
            "##....## ##### ##...## .#####. #### ##....## ##...##"
    };

    private static final int DEFAULT_SEED = 7125146;
    private static final int SIZE = 64;
    private static final int SCALE = 8;
    private static final int FRAMES = 80;
    private static final int DELAY_CS = 5;
    private static final int CENTER = SIZE / 2;
    private static final int HALF_WIDTH = 24;
    private static final int RISE = 14;
    private static final double SLOPE = (double) RISE / HALF_WIDTH;
    private static final double TAU = 2 * Math.PI;

    private static final int BLACK = 0;
    private static final int WHITE = 1;
    private static final int TOP = 2;
    private static final int LEFT = 3;
    private static final int RIGHT = 4;

    private static final int BORDER_OFFSET = 3;
    private static final double BORDER_LIGHTNESS = 0.78;
    private static final double BORDER_CHROMA = 0.90;

    private static final int[] NEIGHBORS = {-1, 1, -SIZE, SIZE};

    private final int[][] colors = new int[FRAMES][8];
    private final List<Line> lines = new ArrayList<>();

    GenerateNeruinaIcon(long seed) {
        SplittableRandom random = new SplittableRandom(seed);
        for (int[] palette : colors) {
            palette[WHITE] = 0xffffff;
        }
        colorTrack(random.split(), TOP, 0.89);
        colorTrack(random.split(), LEFT, 0.78);
        colorTrack(random.split(), RIGHT, 0.673);
        createLines(random.split());
    }

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");
        new GenerateNeruinaIcon(DEFAULT_SEED).write(Path.of("."));
    }

    private static Motion motion(SplittableRandom random, double wave, double strength) {
        double reach = (1.35 + 4.55 * Math.pow(random.nextDouble(), 1.28)) * strength;
        return new Motion(reach, random.nextDouble(TAU), wave, random.nextInt(1, 4));
    }

    private static int regionKey(int index, int face) {
        return face * 2 + (face != BLACK && index >= CENTER * SIZE ? 1 : 0);
    }

    private static boolean adjacent(int p, int q) {
        return q >= 0 && q < SIZE * SIZE && Math.abs(p % SIZE - q % SIZE) <= 1;
    }

    private static void connectFaces(int[] pixels) {
        int[] queue = new int[pixels.length];
        int[] region = new int[pixels.length];
        int[] largest = new int[2 * (RIGHT + 1)];
        int[] area = new int[largest.length];
        for (int start = 0; start < pixels.length; start++) {
            if (region[start] != 0) continue;

            int face = pixels[start];
            int key = regionKey(start, face);
            int count = 1;
            queue[0] = start;
            region[start] = start + 1;
            for (int i = 0; i < count; i++) {
                int p = queue[i];
                for (int delta : NEIGHBORS) {
                    int q = p + delta;
                    if (!adjacent(p, q) || region[q] != 0 || pixels[q] != face) continue;

                    region[q] = start + 1;
                    queue[count++] = q;
                }
            }
            if (count > area[key]) {
                largest[key] = start + 1;
                area[key] = count;
            }
        }

        int count = 0;
        for (int i = 0; i < pixels.length; i++) {
            int key = regionKey(i, pixels[i]);
            if (region[i] == largest[key]) {
                queue[count++] = i;
            } else {
                region[i] = 0;
            }
        }
        for (int i = 0; i < count; i++) {
            int p = queue[i];
            for (int delta : NEIGHBORS) {
                int q = p + delta;
                if (!adjacent(p, q) || region[q] != 0) continue;

                pixels[q] = pixels[p];
                region[q] = region[p];
                queue[count++] = q;
            }
        }
    }

    private static void title(BufferedImage image) {
        for (int row = 0; row < WORD.length; row++) {
            int x = 3, y = (SIZE - WORD.length) / 2 + row;
            for (char c : WORD[row].toCharArray()) {
                if (c == '#') {
                    image.getRaster().setSample(x, y, 0, WHITE);
                }
                x += c == ' ' ? 2 : 1;
            }
        }
    }

    private static BufferedImage enlarge(BufferedImage image) {
        int size = SIZE * GenerateNeruinaIcon.SCALE;
        var enlarged = new BufferedImage(
                size,
                size,
                BufferedImage.TYPE_BYTE_INDEXED,
                (IndexColorModel) image.getColorModel()
        );
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                enlarged.getRaster().setSample(
                        x,
                        y,
                        0,
                        image.getRaster().getSample(
                                x / GenerateNeruinaIcon.SCALE,
                                y / GenerateNeruinaIcon.SCALE,
                                0
                        )
                );
            }
        }
        return enlarged;
    }

    private static IIOMetadata metadata(ImageWriter writer, BufferedImage image, boolean first) throws IOException {
        ImageTypeSpecifier type = new ImageTypeSpecifier(image.getColorModel(), image.getSampleModel());
        IIOMetadata metadata = writer.getDefaultImageMetadata(type, writer.getDefaultWriteParam());
        String format = metadata.getNativeMetadataFormatName();
        IIOMetadataNode root = (IIOMetadataNode) metadata.getAsTree(format);
        IIOMetadataNode control = (IIOMetadataNode) root.getElementsByTagName("GraphicControlExtension").item(0);
        control.setAttribute("delayTime", Integer.toString(DELAY_CS));
        if (first) {
            IIOMetadataNode extensions = new IIOMetadataNode("ApplicationExtensions");
            IIOMetadataNode repeat = new IIOMetadataNode("ApplicationExtension");
            repeat.setAttribute("applicationID", "NETSCAPE");
            repeat.setAttribute("authenticationCode", "2.0");
            repeat.setUserObject(new byte[]{1, 0, 0});
            extensions.appendChild(repeat);
            root.appendChild(extensions);
        }
        metadata.setFromTree(format, root);
        return metadata;
    }

    private void colorTrack(SplittableRandom random, int face, double lightness) {
        int count = random.nextInt(3, 5);
        int phase = random.nextInt(FRAMES) + FRAMES / 3;
        int[] starts = new int[count + 1];
        Oklab[] targets = new Oklab[count];
        double hue = random.nextDouble(TAU);
        int direction = random.nextBoolean() ? 1 : -1;
        for (int i = 0; i < count; i++) {
            starts[i] = phase + i * FRAMES / count + random.nextInt(-4, 5);
            double angle = hue + direction * TAU * (i + random.nextDouble(-.19, 0.19)) / count;
            double chroma = random.nextDouble(.105, 0.158);
            targets[i] = new Oklab(
                    lightness + random.nextDouble(-.025, 0.025),
                    chroma * Math.cos(angle),
                    chroma * Math.sin(angle)
            );
        }
        starts[count] = starts[0] + FRAMES;

        for (int i = 0; i < count; i++) {
            int end = starts[i + 1];
            int fade = random.nextInt(7, 12);
            for (int f = starts[i]; f < end; f++) {
                double t = Math.max(0, 1 - (end - f) / (double) fade);
                Oklab color = targets[i].blend(targets[(i + 1) % count], t * t * (3 - 2 * t));
                int[] palette = colors[Math.floorMod(f, FRAMES)];
                palette[face] = color.rgb();
                palette[face + BORDER_OFFSET] = color.border().rgb();
            }
        }
    }

    private void createLines(SplittableRandom random) {
        double phase = random.nextDouble(TAU);
        for (int sign : new int[]{-1, 1}) {
            for (int row = CENTER - 2 * RISE; row < CENTER + 2 * RISE; row++) {
                int[] path = new int[SIZE - 2];
                int length = 0;
                for (int i = 1; i < SIZE - 1; i++) {
                    int x = sign < 0 ? SIZE - 1 - i : i;
                    int y = row + (int) Math.round((i + 0.5 - CENTER) * SLOPE);
                    if (y > 0 && y < SIZE - 1) {
                        path[length++] = y * SIZE + x;
                    }
                }
                double wave = phase + sign * (row - CENTER) * Math.PI / RISE;
                lines.add(new Line(
                        Arrays.copyOf(path, length),
                        motion(random, wave, 0.50),
                        motion(random, -wave, 0.50)
                ));
            }
        }
        for (int x = CENTER - HALF_WIDTH; x < CENTER + HALF_WIDTH; x++) {
            int[] path = new int[SIZE - 2];
            for (int y = 1; y < SIZE - 1; y++) {
                path[y - 1] = y * SIZE + x;
            }
            double wave = phase + (x < CENTER ? x + 1 - CENTER : x - CENTER) * TAU / HALF_WIDTH;
            lines.add(new Line(
                    path,
                    motion(random, wave + Math.PI, 1),
                    motion(random, -wave, 0.67))
            );
        }
    }

    private int[] cube(double time) {
        int[] pixels = new int[SIZE * SIZE];
        for (int x = CENTER - HALF_WIDTH; x < CENTER + HALF_WIDTH; x++) {
            int step = (int) Math.round(Math.abs(x + 0.5 - CENTER) * SLOPE);
            for (int y = CENTER - 2 * RISE + step; y < CENTER + 2 * RISE - step; y++) {
                pixels[y * SIZE + x] = y < CENTER - step ? TOP : x < CENTER ? LEFT : RIGHT;
            }
        }
        int[] scratch = new int[SIZE];
        for (Line line : lines) {
            line.shift(pixels, time, scratch);
        }
        return pixels;
    }

    private BufferedImage render(int frame) {
        frame = Math.floorMod(frame, FRAMES);
        int[] pixels = cube(TAU * frame / FRAMES);

        int gap = WORD.length / 2 + 1;
        Arrays.fill(pixels, (CENTER - gap) * SIZE, (CENTER + gap) * SIZE, BLACK);
        connectFaces(pixels);

        int[] palette = colors[frame];
        var model = new IndexColorModel(3, palette.length, palette, 0, false, -1, DataBuffer.TYPE_BYTE);
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_BYTE_INDEXED, model);
        for (int x = 1; x < SIZE - 1; x++) {
            for (int y = 1; y < SIZE - 1; y++) {
                int i = y * SIZE + x;
                int face = pixels[i];
                if (face == BLACK) continue;

                boolean border = pixels[i - 1] != face
                        || pixels[i + 1] != face
                        || pixels[i - SIZE] != face
                        || pixels[i + SIZE] != face;
                image.getRaster().setSample(x, y, 0, border ? face + BORDER_OFFSET : face);
            }
        }
        title(image);
        return image;
    }

    private void write(Path out) throws IOException {
        Files.createDirectories(out);
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (
                OutputStream file = Files.newOutputStream(out.resolve("icon.gif"));
                ImageOutputStream stream = ImageIO.createImageOutputStream(file)
        ) {
            writer.setOutput(stream);
            writer.prepareWriteSequence(null);
            for (int i = 0; i < FRAMES; i++) {
                BufferedImage frame = enlarge(render(i));
                if (i == 0) {
                    ImageIO.write(frame, "png", out.resolve("icon.png").toFile());
                }
                IIOMetadata metadata = metadata(writer, frame, i == 0);
                writer.writeToSequence(new IIOImage(frame, null, metadata), writer.getDefaultWriteParam());
            }
            writer.endWriteSequence();
        } finally {
            writer.dispose();
        }
    }

    // https://bottosson.github.io/posts/oklab/
    private record Oklab(double l, double a, double b) {
        private static double cube(double x) {
            return x * x * x;
        }

        private static int channel(double linear) {
            double x = Math.max(0, Math.min(1, linear));
            return (int) Math.round(255 * (x <= 0.0031308 ? 12.92 * x : 1.055 * Math.pow(x, 1 / 2.4) - 0.055));
        }

        private Oklab blend(Oklab to, double t) {
            return new Oklab(l + (to.l - l) * t, a + (to.a - a) * t, b + (to.b - b) * t);
        }

        private Oklab border() {
            return new Oklab(l * BORDER_LIGHTNESS, a * BORDER_CHROMA, b * BORDER_CHROMA);
        }

        private int rgb() {
            double p = cube(l + 0.3963377774 * a + 0.2158037573 * b);
            double q = cube(l - 0.1055613458 * a - 0.0638541728 * b);
            double r = cube(l - 0.0894841775 * a - 1.2914855480 * b);
            int red = channel(4.0767416621 * p - 3.3077115913 * q + 0.2309699292 * r);
            int green = channel(-1.2684380046 * p + 2.6097574011 * q - 0.3413193965 * r);
            int blue = channel(-.0041960863 * p - 0.7034186147 * q + 1.7076147010 * r);
            return red << 16 | green << 8 | blue;
        }
    }

    private record Motion(double reach, double phase, double wave, int speed) {
        private static final double BIAS = 0.27, COARSE = 0.31, DETAIL = 0.54, FINE = 0.21;

        private double sample(double time) {
            double coarse = Math.sin(time + wave);
            double detail = Math.sin(speed * time + phase);
            double fine = Math.sin(3 * time + wave - phase);
            return reach * (BIAS + COARSE * coarse + DETAIL * detail + FINE * fine);
        }
    }

    private record Line(int[] path, Motion forward, Motion backward) {
        private void shift(int[] pixels, double time, int[] scratch) {
            int offset = (int) Math.round((forward.sample(time) - backward.sample(time)) * 0.7);
            if (offset == 0) return;

            int first = path.length, last = -1;
            for (int i = 0; i < path.length; i++) {
                scratch[i] = pixels[path[i]];
                if (scratch[i] != BLACK) {
                    first = Math.min(first, i);
                    last = i;
                }
            }
            if (last < first) return;

            offset = Math.max(-first, Math.min(path.length - 1 - last, offset));
            for (int i = 0; i < path.length; i++) {
                int source = i - offset;
                pixels[path[i]] = source >= first && source <= last ? scratch[source] : BLACK;
            }
        }
    }
}
