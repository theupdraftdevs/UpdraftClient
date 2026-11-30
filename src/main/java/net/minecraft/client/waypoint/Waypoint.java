package net.minecraft.client.waypoint;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class Waypoint {
   public final String name;
   public final int x;
   public final int y;
   public final int z;
   public final int dimension;

   public Waypoint(String name, int x, int y, int z, int dimension) {
      this.name = name;
      this.x = x;
      this.y = y;
      this.z = z;
      this.dimension = dimension;
   }
}
