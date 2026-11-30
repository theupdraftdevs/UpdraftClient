package net.minecraft.client.waypoint;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.lax1dude.eaglercraft.internal.vfs2.VFile2;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Stores block-specific waypoints created with the waypoint key. Waypoints are
 * global (not per-world) and tagged with a dimension so the HUD only shows the
 * ones that are reachable in the current dimension.
 */
@OnlyIn(Dist.CLIENT)
public class WaypointManager {
   private static final Logger LOGGER = LogManager.getLogger();
   private final VFile2 file;
   private final List<Waypoint> waypoints = new ArrayList<>();

   public WaypointManager(VFile2 gameDir) {
      this.file = new VFile2(gameDir, "waypoints.txt");
      this.load();
   }

   public List<Waypoint> getWaypoints() {
      return Collections.unmodifiableList(this.waypoints);
   }

   public List<Waypoint> getWaypoints(int dimension) {
      List<Waypoint> list = new ArrayList<>();
      for (Waypoint waypoint : this.waypoints) {
         if (waypoint.dimension == dimension) {
            list.add(waypoint);
         }
      }
      return list;
   }

   public Waypoint add(String name, int x, int y, int z, int dimension) {
      Waypoint waypoint = new Waypoint(name, x, y, z, dimension);
      this.waypoints.add(waypoint);
      this.save();
      return waypoint;
   }

   public void clear() {
      this.waypoints.clear();
      this.save();
   }

   private void load() {
      if (!this.file.exists()) {
         return;
      }

      try (BufferedReader reader = new BufferedReader(new InputStreamReader(this.file.getInputStream(), StandardCharsets.UTF_8))) {
         String line;
         while ((line = reader.readLine()) != null) {
            String[] parts = line.split("\t", -1);
            if (parts.length < 5) {
               continue;
            }

            try {
               this.waypoints.add(new Waypoint(parts[0], Integer.parseInt(parts[1]), Integer.parseInt(parts[2]),
                     Integer.parseInt(parts[3]), Integer.parseInt(parts[4])));
            } catch (NumberFormatException var7) {
               LOGGER.warn("Skipping bad waypoint: {}", (Object)line);
            }
         }
      } catch (Exception exception) {
         LOGGER.error("Failed to load waypoints", (Throwable)exception);
      }
   }

   private void save() {
      try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(this.file.getOutputStream(), StandardCharsets.UTF_8))) {
         for (Waypoint waypoint : this.waypoints) {
            writer.println(waypoint.name + "\t" + waypoint.x + "\t" + waypoint.y + "\t" + waypoint.z + "\t" + waypoint.dimension);
         }
      } catch (Exception exception) {
         LOGGER.error("Failed to save waypoints", (Throwable)exception);
      }
   }
}
