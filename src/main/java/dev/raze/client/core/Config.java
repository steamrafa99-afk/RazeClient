package dev.raze.client.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;

/** Perfis em JSON (um arquivo por perfil) e temas .raze-theme. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    public final Modules modules;
    public Themes.Look look = new Themes.Look();
    private final Path dir;
    private String profile = "Default";

    public Config(Path dir, Modules modules) { this.dir = dir; this.modules = modules; }
    public String profile() { return profile; }
    public Path themesDir() { return dir.resolve("themes"); }

    private static String checkName(String name) {
        String n = name == null ? "" : name.trim();
        if (!n.matches("[A-Za-z0-9 _-]{1,24}")) throw new IllegalArgumentException("Nome: 1 a 24 letras, números, espaço, _ ou -");
        return n;
    }
    private Path file(String name) { return dir.resolve("profiles").resolve(checkName(name) + ".json"); }

    private static void write(Path target, JsonObject json) throws IOException {
        Files.createDirectories(target.getParent());
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(tmp, GSON.toJson(json), StandardCharsets.UTF_8);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    public void save() throws IOException {
        JsonObject root = new JsonObject();
        root.add("look", GSON.toJsonTree(look));
        JsonObject all = new JsonObject();
        for (Module m : modules.all) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.enabled);
            o.addProperty("key", m.key);
            o.addProperty("favorite", m.favorite);
            o.addProperty("x", m.x);
            o.addProperty("y", m.y);
            o.addProperty("scale", m.scale);
            JsonObject s = new JsonObject();
            for (Setting set : m.settings) s.addProperty(set.name, set.get());
            o.add("settings", s);
            all.add(m.id, o);
        }
        root.add("modules", all);
        write(file(profile), root);
        Files.writeString(dir.resolve("active.txt"), profile);
    }

    /** Carrega o último perfil usado. */
    public void start() {
        try { load(Files.readString(dir.resolve("active.txt")).trim()); }
        catch (IOException | IllegalArgumentException e) { load("Default"); }
    }

    /** Arquivo ausente ou corrompido resulta nos valores padrão. */
    public void load(String name) {
        Path source = file(name);
        profile = checkName(name);
        modules.all.forEach(Module::reset);
        look = new Themes.Look();
        if (!Files.exists(source)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(source)).getAsJsonObject();
            Themes.Look l = GSON.fromJson(root.get("look"), Themes.Look.class);
            if (l != null) { l.sanitize(); look = l; }
            JsonObject all = root.getAsJsonObject("modules");
            for (Module m : modules.all) {
                JsonObject o = all.getAsJsonObject(m.id);
                if (o == null) continue;
                m.enabled = o.get("enabled").getAsBoolean();
                m.key = o.get("key").getAsInt();
                m.favorite = o.has("favorite") && o.get("favorite").getAsBoolean();
                m.x = o.get("x").getAsDouble();
                m.y = o.get("y").getAsDouble();
                m.scale = Math.max(0.5, Math.min(3, o.get("scale").getAsDouble()));
                JsonObject s = o.getAsJsonObject("settings");
                for (Setting set : m.settings) if (s.has(set.name)) set.set(s.get(set.name).getAsDouble());
            }
        } catch (IOException | RuntimeException e) {
            System.err.println("[RazeClient] perfil inválido, usando padrão: " + e.getMessage());
            try { Files.copy(source, source.resolveSibling(source.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING); }
            catch (IOException ignored) { }
        }
    }

    public List<String> profiles() throws IOException {
        Path p = dir.resolve("profiles");
        if (!Files.isDirectory(p)) return List.of();
        try (Stream<Path> files = Files.list(p)) {
            return files.map(f -> f.getFileName().toString()).filter(f -> f.endsWith(".json"))
                .map(f -> f.substring(0, f.length() - 5)).sorted().toList();
        }
    }

    /** Cria (ou duplica) um perfil com as opções atuais e passa a usá-lo. */
    public void saveAs(String name) throws IOException {
        String n = checkName(name);
        if (Files.exists(file(n))) throw new IllegalArgumentException("Já existe um perfil com esse nome");
        save();
        profile = n;
        save();
    }

    public void delete(String name) throws IOException {
        if (checkName(name).equalsIgnoreCase(profile)) throw new IllegalArgumentException("Troque de perfil antes de excluir este");
        Files.deleteIfExists(file(name));
    }

    public Path exportTheme(String name) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("format", "raze-theme");
        root.add("look", GSON.toJsonTree(look));
        Path target = themesDir().resolve(checkName(name) + ".raze-theme");
        write(target, root);
        return target;
    }

    public void importTheme(String name) throws IOException {
        Path source = themesDir().resolve(checkName(name) + ".raze-theme");
        if (!Files.exists(source) || Files.size(source) > 10_000) throw new IllegalArgumentException("Tema não encontrado");
        try {
            JsonObject root = JsonParser.parseString(Files.readString(source)).getAsJsonObject();
            if (!"raze-theme".equals(root.get("format").getAsString())) throw new IllegalArgumentException("Não é um .raze-theme");
            Themes.Look l = GSON.fromJson(root.get("look"), Themes.Look.class);
            l.sanitize();
            look = l;
        } catch (RuntimeException e) { throw new IllegalArgumentException("Tema inválido"); }
    }
}
