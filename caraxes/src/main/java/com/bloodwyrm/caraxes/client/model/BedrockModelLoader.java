package com.bloodwyrm.caraxes.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.Direction;

public final class BedrockModelLoader {
    private BedrockModelLoader() {
    }

    public static BedrockModel load(JsonObject root) {
        return load(root, 1.0);
    }

    public static BedrockModel load(JsonObject root, double scale) {
        JsonArray geometries = root.getAsJsonArray("minecraft:geometry");
        if (geometries != null && !geometries.isEmpty()) {
            JsonObject geo = geometries.get(0).getAsJsonObject();
            JsonObject desc = geo.getAsJsonObject("description");
            String identifier = desc.get("identifier").getAsString();
            int texW = desc.get("texture_width").getAsInt();
            int texH = desc.get("texture_height").getAsInt();
            Map<String, JsonObject> rawBones = new LinkedHashMap<>();

            for (JsonElement e : geo.getAsJsonArray("bones")) {
                JsonObject b = e.getAsJsonObject();
                rawBones.put(b.get("name").getAsString(), b);
            }

            Map<String, List<String>> childrenOf = new HashMap<>();
            List<String> rootNames = new ArrayList<>();

            for (Entry<String, JsonObject> entry : rawBones.entrySet()) {
                JsonElement parent = entry.getValue().get("parent");
                if (parent != null && rawBones.containsKey(parent.getAsString())) {
                    childrenOf.computeIfAbsent(parent.getAsString(), k -> new ArrayList<>()).add(entry.getKey());
                } else {
                    rootNames.add(entry.getKey());
                }
            }

            List<ModelBone> roots = new ArrayList<>();
            List<ModelBone> all = new ArrayList<>();
            Map<String, ModelBone> byName = new HashMap<>();

            for (String name : rootNames) {
                roots.add(buildBone(name, null, rawBones, childrenOf, texW, texH, all, byName, scale));
            }

            return new BedrockModel(identifier, texW, texH, roots, all, byName);
        } else {
            throw new JsonParseException("No minecraft:geometry entry");
        }
    }

    private static ModelBone buildBone(
        String name,
        ModelBone parent,
        Map<String, JsonObject> raw,
        Map<String, List<String>> childrenOf,
        int texW,
        int texH,
        List<ModelBone> all,
        Map<String, ModelBone> byName,
        double scale
    ) {
        JsonObject json = raw.get(name);
        double[] pivot = vec(json, "pivot");
        double[] rot = vec(json, "rotation");
        Double boneInflate = json.has("inflate") ? json.get("inflate").getAsDouble() : null;
        ModelBone bone = new ModelBone(
            name,
            parent,
            (float)(-pivot[0] * scale),
            (float)(pivot[1] * scale),
            (float)(pivot[2] * scale),
            (float)Math.toRadians(-rot[0]),
            (float)Math.toRadians(-rot[1]),
            (float)Math.toRadians(rot[2])
        );
        bone.index = all.size();
        all.add(bone);
        byName.put(name, bone);
        if (json.has("cubes")) {
            for (JsonElement c : json.getAsJsonArray("cubes")) {
                bone.cubes.add(buildCube(c.getAsJsonObject(), boneInflate, texW, texH, scale));
            }
        }

        if (json.has("poly_mesh")) {
            bone.meshes.add(buildMesh(json.getAsJsonObject("poly_mesh"), texW, texH, scale));
        }

        for (String child : childrenOf.getOrDefault(name, List.of())) {
            bone.children.add(buildBone(child, bone, raw, childrenOf, texW, texH, all, byName, scale));
        }

        return bone;
    }

    /**
     * A Bedrock poly_mesh: positions, normals and uvs, and polys as lists of three or four [position, normal, uv]
     * index triples. As in Bedrock, uvs count v up from the bottom of the texture; with normalized_uvs they are
     * fractions of it, otherwise texels. Each corner becomes a vertex of its own (positions and normals mirrored in x
     * like the cubes'); a triangle repeats its last corner so it can be drawn as a quad.
     */
    private static ModelMesh buildMesh(JsonObject json, int texW, int texH, double scale) {
        JsonArray positions = json.getAsJsonArray("positions");
        JsonArray normals = json.getAsJsonArray("normals");
        JsonArray uvs = json.getAsJsonArray("uvs");
        JsonArray polys = json.getAsJsonArray("polys");
        boolean normalized = json.has("normalized_uvs") && json.get("normalized_uvs").getAsBoolean();
        int corners = polys.size() * 4;
        float[] x = new float[corners], y = new float[corners], z = new float[corners];
        float[] nx = new float[corners], ny = new float[corners], nz = new float[corners];
        float[] u = new float[corners], v = new float[corners];
        int[] faces = new int[corners];
        int k = 0;

        for (JsonElement pe : polys) {
            JsonArray poly = pe.getAsJsonArray();
            if (poly.size() != 3 && poly.size() != 4) {
                throw new JsonParseException("poly_mesh polygons need 3 or 4 corners, not " + poly.size());
            }

            for (int c = 0; c < 4; c++) {
                JsonArray idx = poly.get(Math.min(c, poly.size() - 1)).getAsJsonArray();
                double[] p = toArray(positions.get(idx.get(0).getAsInt()).getAsJsonArray());
                double[] n = toArray(normals.get(idx.get(1).getAsInt()).getAsJsonArray());
                double[] t = toArray(uvs.get(idx.get(2).getAsInt()).getAsJsonArray());
                x[k] = (float)(-p[0] * scale / 16.0);
                y[k] = (float)(p[1] * scale / 16.0);
                z[k] = (float)(p[2] * scale / 16.0);
                double len = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
                if (len < 1.0E-9) {
                    len = 1.0;
                }

                nx[k] = (float)(-n[0] / len);
                ny[k] = (float)(n[1] / len);
                nz[k] = (float)(n[2] / len);
                u[k] = (float)(normalized ? t[0] : t[0] / texW);
                v[k] = (float)(normalized ? 1.0 - t[1] : 1.0 - t[1] / texH);
                faces[k] = k;
                k++;
            }
        }

        return new ModelMesh(x, y, z, nx, ny, nz, u, v, faces);
    }

    private static ModelCube buildCube(JsonObject json, Double boneInflate, int texW, int texH, double scale) {
        boolean mirror = json.has("mirror") && json.get("mirror").getAsBoolean();
        double inflate = json.has("inflate") ? json.get("inflate").getAsDouble() / 16.0 : (boneInflate == null ? 0.0 : boneInflate / 16.0);
        double[] size = vec(json, "size");
        double[] origin = vec(json, "origin");
        double[] rot = vec(json, "rotation");
        double[] pivot = vec(json, "pivot");
        inflate *= scale;
        double ox = -(origin[0] + size[0]) * scale / 16.0;
        double oy = origin[1] * scale / 16.0;
        double oz = origin[2] * scale / 16.0;
        double sx = size[0] * scale / 16.0;
        double sy = size[1] * scale / 16.0;
        double sz = size[2] * scale / 16.0;
        BedrockModelLoader.VertexSet vs = new BedrockModelLoader.VertexSet(ox, oy, oz, sx, sy, sz, inflate);
        JsonElement uvEl = json.get("uv");
        boolean boxUv = uvEl == null || uvEl.isJsonArray();
        Direction[] order = new Direction[]{Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN};
        ModelCube.Quad[] quads = new ModelCube.Quad[6];

        for (int i = 0; i < order.length; i++) {
            Direction dir = order[i];
            int uvRotation = 0;
            double[] uv;
            double[] uvSize;
            if (boxUv) {
                double[] box = uvEl == null ? new double[]{0.0, 0.0} : toArray(uvEl.getAsJsonArray());
                double fx = Math.floor(size[0]);
                double fy = Math.floor(size[1]);
                double fz = Math.floor(size[2]);
                switch (dir) {
                    case WEST:
                        uv = new double[]{box[0] + fz + fx, box[1] + fz};
                        uvSize = new double[]{fz, fy};
                        break;
                    case EAST:
                        uv = new double[]{box[0], box[1] + fz};
                        uvSize = new double[]{fz, fy};
                        break;
                    case NORTH:
                        uv = new double[]{box[0] + fz, box[1] + fz};
                        uvSize = new double[]{fx, fy};
                        break;
                    case SOUTH:
                        uv = new double[]{box[0] + fz + fx + fz, box[1] + fz};
                        uvSize = new double[]{fx, fy};
                        break;
                    case UP:
                        uv = new double[]{box[0] + fz, box[1]};
                        uvSize = new double[]{fx, fz};
                        break;
                    default:
                        uv = new double[]{box[0] + fz + fx, box[1] + fz};
                        uvSize = new double[]{fx, -fz};
                }
            } else {
                JsonObject faces = uvEl.getAsJsonObject();
                JsonObject face = faces.has(dir.getName()) ? faces.getAsJsonObject(dir.getName()) : null;
                if (face == null || !face.has("uv")) {
                    continue;
                }

                uv = toArray(face.getAsJsonArray("uv"));
                uvSize = face.has("uv_size") ? toArray(face.getAsJsonArray("uv_size")) : new double[]{0.0, 0.0};
                uvRotation = face.has("uv_rotation") ? face.get("uv_rotation").getAsInt() : 0;
            }

            quads[i] = buildQuad(vs.forDirection(dir, boxUv, mirror), uv, uvSize, uvRotation, texW, texH, mirror, dir);
        }

        return new ModelCube(
            (float)(-pivot[0] * scale),
            (float)(pivot[1] * scale),
            (float)(pivot[2] * scale),
            (float)Math.toRadians(-rot[0]),
            (float)Math.toRadians(-rot[1]),
            (float)Math.toRadians(rot[2]),
            (float)(size[0] * scale),
            (float)(size[1] * scale),
            (float)(size[2] * scale),
            quads
        );
    }

    private static ModelCube.Quad buildQuad(
        double[][] verts, double[] uvPos, double[] uvSize, int uvRotation, int texW, int texH, boolean mirror, Direction dir
    ) {
        float u = (float)uvPos[0];
        float v = (float)uvPos[1];
        float uWidth = (float)((uvPos[0] + uvSize[0]) / (double)texW);
        float vHeight = (float)((uvPos[1] + uvSize[1]) / (double)texH);
        u /= (float)texW;
        v /= (float)texH;
        float nx = (float)dir.getStepX();
        float ny = (float)dir.getStepY();
        float nz = (float)dir.getStepZ();
        if (!mirror) {
            float t = uWidth;
            uWidth = u;
            u = t;
        } else {
            nx = -nx;
        }
        float[] uvs = switch ((uvRotation % 360 + 360) % 360 / 90) {
            case 1 -> new float[]{uWidth, v, uWidth, vHeight, u, vHeight, u, v};
            case 2 -> new float[]{uWidth, vHeight, u, vHeight, u, v, uWidth, v};
            case 3 -> new float[]{u, vHeight, u, v, uWidth, v, uWidth, vHeight};
            default -> new float[]{u, v, uWidth, v, uWidth, vHeight, u, vHeight};
        };
        ModelCube.Quad q = new ModelCube.Quad(nx, ny, nz, dir);

        for (int i = 0; i < 4; i++) {
            q.x[i] = (float)verts[i][0];
            q.y[i] = (float)verts[i][1];
            q.z[i] = (float)verts[i][2];
            q.u[i] = uvs[i * 2];
            q.v[i] = uvs[i * 2 + 1];
        }

        return q;
    }

    private static double[] vec(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        return e != null && e.isJsonArray() ? toArray(e.getAsJsonArray()) : new double[]{0.0, 0.0, 0.0};
    }

    private static double[] toArray(JsonArray arr) {
        double[] out = new double[arr.size()];

        for (int i = 0; i < out.length; i++) {
            out[i] = arr.get(i).getAsDouble();
        }

        return out;
    }

    private static record VertexSet(
        double[] bottomLeftBack,
        double[] bottomRightBack,
        double[] topLeftBack,
        double[] topRightBack,
        double[] topLeftFront,
        double[] topRightFront,
        double[] bottomLeftFront,
        double[] bottomRightFront
    ) {
        VertexSet(double ox, double oy, double oz, double sx, double sy, double sz, double i) {
            this(
                new double[]{ox - i, oy - i, oz - i},
                new double[]{ox - i, oy - i, oz + sz + i},
                new double[]{ox - i, oy + sy + i, oz - i},
                new double[]{ox - i, oy + sy + i, oz + sz + i},
                new double[]{ox + sx + i, oy + sy + i, oz - i},
                new double[]{ox + sx + i, oy + sy + i, oz + sz + i},
                new double[]{ox + sx + i, oy - i, oz - i},
                new double[]{ox + sx + i, oy - i, oz + sz + i}
            );
        }

        double[][] west() {
            return new double[][]{this.topRightBack, this.topLeftBack, this.bottomLeftBack, this.bottomRightBack};
        }

        double[][] east() {
            return new double[][]{this.topLeftFront, this.topRightFront, this.bottomRightFront, this.bottomLeftFront};
        }

        double[][] north() {
            return new double[][]{this.topLeftBack, this.topLeftFront, this.bottomLeftFront, this.bottomLeftBack};
        }

        double[][] south() {
            return new double[][]{this.topRightFront, this.topRightBack, this.bottomRightBack, this.bottomRightFront};
        }

        double[][] up() {
            return new double[][]{this.topRightBack, this.topRightFront, this.topLeftFront, this.topLeftBack};
        }

        double[][] down() {
            return new double[][]{this.bottomLeftBack, this.bottomLeftFront, this.bottomRightFront, this.bottomRightBack};
        }

        double[][] forDirection(Direction dir, boolean boxUv, boolean mirror) {
            return switch (dir) {
                case WEST -> mirror ? this.east() : this.west();
                case EAST -> mirror ? this.west() : this.east();
                case NORTH -> this.north();
                case SOUTH -> this.south();
                case UP -> mirror && !boxUv ? this.down() : this.up();
                case DOWN -> mirror && !boxUv ? this.up() : this.down();
                default -> throw new IncompatibleClassChangeError();
            };
        }
    }
}
