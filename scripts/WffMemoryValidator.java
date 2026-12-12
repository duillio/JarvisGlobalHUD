import javax.imageio.ImageIO;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;

/**
 * Validates watchface.xml structure, resource integrity, WFF v2 memory limits
 * (Interactive <= 100 MB, Ambient <= 10 MB), and AOD lit-pixel ratio (<= 15%).
 */
public class WffMemoryValidator {
    static final long AMBIENT_LIMIT_BYTES = 10L * 1024 * 1024;
    static final long INTERACTIVE_LIMIT_BYTES = 100L * 1024 * 1024;

    public static void main(String[] args) throws Exception {
        File root = new File(args.length > 0 ? args[0] : ".");
        File xmlFile = new File(root, "watchface/src/main/res/raw/watchface.xml");
        File resDir = new File(root, "watchface/src/main/res/drawable-nodpi");
        File aodPreview = new File(root, "assets/previews/preview_aod.png");

        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        Document doc = dbf.newDocumentBuilder().parse(xmlFile);
        Element wf = doc.getDocumentElement();
        if (!"WatchFace".equals(wf.getTagName())) throw new IllegalStateException("Root must be WatchFace");

        String width = wf.getAttribute("width");
        String height = wf.getAttribute("height");
        String clip = wf.getAttribute("clipShape");
        System.out.println("WFF Root: " + width + "x" + height + " clipShape=" + clip);

        Set<String> interactiveRes = new LinkedHashSet<>();
        Set<String> ambientRes = new LinkedHashSet<>();

        NodeList images = doc.getElementsByTagName("Image");
        for (int i = 0; i < images.getLength(); i++) {
            Element el = (Element) images.item(i);
            String resName = el.getAttribute("resource");
            if (resName.startsWith("[")) continue; // Complication expression
            File f = new File(resDir, resName + ".png");
            if (!f.exists()) {
                throw new IllegalStateException("Missing drawable resource referenced in watchface.xml: " + resName);
            }
            if (isInsideGroup(el, "aod_hud")) {
                ambientRes.add(resName);
            } else {
                interactiveRes.add(resName);
            }
        }

        long interactiveBytes = sumMemory(resDir, interactiveRes);
        long ambientBytes = sumMemory(resDir, ambientRes);

        System.out.printf("Interactive unique drawables (%d): %.2f MB / 100.00 MB limit%n",
            interactiveRes.size(), interactiveBytes / (1024.0 * 1024.0));
        System.out.printf("Ambient/AOD unique drawables (%d): %.2f MB / 10.00 MB limit%n",
            ambientRes.size(), ambientBytes / (1024.0 * 1024.0));

        if (interactiveBytes > INTERACTIVE_LIMIT_BYTES) throw new IllegalStateException("Exceeded 100 MB interactive limit!");
        if (ambientBytes > AMBIENT_LIMIT_BYTES) throw new IllegalStateException("Exceeded 10 MB ambient limit!");

        if (aodPreview.exists()) {
            BufferedImage img = ImageIO.read(aodPreview);
            long lit = 0, total = 0;
            int r = img.getWidth() / 2;
            for (int y = 0; y < img.getHeight(); y++) {
                for (int x = 0; x < img.getWidth(); x++) {
                    int dx = x - r, dy = y - r;
                    if (dx * dx + dy * dy <= r * r) {
                        total++;
                        int rgb = img.getRGB(x, y);
                        int lum = (((rgb >> 16) & 0xFF) + ((rgb >> 8) & 0xFF) + (rgb & 0xFF)) / 3;
                        if (lum > 18) lit++;
                    }
                }
            }
            double pct = (lit * 100.0) / total;
            System.out.printf("AOD OLED lit-pixel ratio: %.2f%% (target <= 15.0%%)%n", pct);
            if (pct > 15.0) throw new IllegalStateException("AOD lit pixel ratio exceeds 15%!");
        }

        System.out.println("WFF VALIDATION PASSED!");
    }

    static boolean isInsideGroup(Node n, String groupName) {
        Node cur = n.getParentNode();
        while (cur != null) {
            if (cur instanceof Element && "Group".equals(cur.getNodeName())
                && groupName.equals(((Element) cur).getAttribute("name"))) {
                return true;
            }
            cur = cur.getParentNode();
        }
        return false;
    }

    static long sumMemory(File resDir, Set<String> names) throws Exception {
        long bytes = 0;
        for (String name : names) {
            BufferedImage img = ImageIO.read(new File(resDir, name + ".png"));
            bytes += (long) img.getWidth() * img.getHeight() * 4L; // RGBA8888
        }
        return bytes;
    }
}
