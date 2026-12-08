import com.bloodwyrm.caraxes.client.DragonProfile;
import com.bloodwyrm.caraxes.client.model.BedrockModel;
import com.bloodwyrm.caraxes.client.model.BedrockModelLoader;
import com.bloodwyrm.caraxes.client.render.WingMembrane;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.FileReader;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Prints a dragon's wing membrane layout in texture space (WingMembrane.debugLayout) as JSON, for painting the
 * membrane texture offline: the four fingers (wrist, tip), the arm (wrist to shoulder), the flank, the inner panel's
 * trailing edge and the finger panels' trailing edges, as flat [u, v, u, v, ...] lists.
 *
 * usage: LayoutDump <resources dir> <profile>  (compile and run on the same classpath as PoseDump)
 */
public final class LayoutDump {
    public static void main(String[] args) throws Exception {
        Path res = Path.of(args[0]);
        DragonProfile profile = DragonProfile.ALL.stream().filter(p -> p.name.equals(args[1])).findFirst().orElseThrow();
        JsonObject geo;
        try (FileReader r = new FileReader(res.resolve("assets/caraxes/" + profile.geometry.getPath()).toFile())) {
            geo = JsonParser.parseReader(r).getAsJsonObject();
        }
        BedrockModel model = BedrockModelLoader.load(geo, profile.geometryScale);
        model.profile = profile;
        WingMembrane.hideLegacyPanels(model);
        StringBuilder sb = new StringBuilder("[\n");
        float[][] lay = WingMembrane.debugLayout(model);
        for (int i = 0; i < lay.length; i++) {
            sb.append(" [");
            for (int j = 0; j < lay[i].length; j++) {
                sb.append(j == 0 ? "" : ", ").append(String.format(Locale.ROOT, "%.5f", lay[i][j]));
            }
            sb.append(i + 1 < lay.length ? "],\n" : "]\n");
        }
        System.out.print(sb.append("]\n"));
    }
}
