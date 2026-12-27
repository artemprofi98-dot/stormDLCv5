package storm;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.*;
import net.minecraft.world.Heightmap;
import java.util.*;

/** Снег на блоках и ледяные осколки при убийстве. */
class Extra {
    record Shard(Vec3d pos, Vec3d vel, long time, double size, double spin) {}
    static final List<Shard> shards = new ArrayList<>();
    static final List<Box> snow = new ArrayList<>();
    static long scanned;

    static void shatter(LivingEntity e) {
        e.setInvisible(true);
        Random r = new Random();
        double w = e.getWidth(), h = e.getHeight();
        for (int i = 0; i < Storm.val("KillEffect", "Shards"); i++) {
            Vec3d off = new Vec3d((r.nextDouble() - 0.5) * w, r.nextDouble() * h, (r.nextDouble() - 0.5) * w);
            Vec3d vel = new Vec3d(off.x * 5 + r.nextGaussian() * 0.7, 1 + r.nextDouble() * 2.5, off.z * 5 + r.nextGaussian() * 0.7);
            shards.add(new Shard(e.getPos().add(off), vel, System.currentTimeMillis(), 0.05 + r.nextDouble() * 0.12, r.nextDouble() * 6));
        }
        e.playSound(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, 2, 0.7f);
    }

    static void shards() {
        long now = System.currentTimeMillis();
        shards.removeIf(s -> now - s.time() > 1500);
        for (Shard s : shards) {
            double t = (now - s.time()) / 1000.0, a = s.spin() + t * 7, z = s.size();
            Vec3d c = s.pos().add(s.vel().multiply(t)).add(0, -4.5 * t * t, 0);
            Vec3d x = new Vec3d(Math.cos(a) * z, Math.sin(a) * z, 0), y = new Vec3d(0, Math.cos(a) * z, Math.sin(a) * z);
            int al = (int) (220 * Math.max(0, 1 - t / 1.5));
            int light = al << 24 | 0xE8FAFF, ice = al << 24 | 0x7FD0FF;
            Visuals.quad(c.add(x), light, c.add(y), ice, c.subtract(x.multiply(0.6)), ice, c.subtract(y.multiply(1.4)), light);
        }
    }

    static void snow() {
        var mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        if (now - scanned > 700) {
            scanned = now;
            snow.clear();
            int rad = (int) Storm.val("SnowWorld", "Radius");
            BlockPos me = mc.player.getBlockPos();
            for (int dx = -rad; dx <= rad; dx++)
                for (int dz = -rad; dz <= rad; dz++) {
                    int x = me.getX() + dx, z = me.getZ() + dz;
                    BlockPos p = new BlockPos(x, mc.world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z) - 1, z);
                    var shape = mc.world.getBlockState(p).getCollisionShape(mc.world, p);
                    if (!shape.isEmpty()) snow.add(shape.getBoundingBox().offset(p));
                }
        }
        boolean night = mc.world.getTimeOfDay() % 24000 > 13000;
        Visuals.begin();
        for (Box b : snow) {
            double y = b.maxY + 0.04;
            int v = (int) (Math.abs(b.minX * 7 + b.minZ * 13) % 4) * 3;
            int col = 0xFF000000 | (night ? (0x8C + v) << 16 | (0x9C + v) << 8 | 0xC0 + v : (0xEC + v) << 16 | (0xF2 + v) << 8 | 0xF6 + v);
            Vec3d a = new Vec3d(b.minX, y, b.minZ), c = new Vec3d(b.maxX, y, b.minZ);
            Vec3d d = new Vec3d(b.maxX, y, b.maxZ), e = new Vec3d(b.minX, y, b.maxZ);
            Visuals.quad(a, col, c, col, d, col, e, col);
            Vec3d[] edge = {a, c, d, e, a};
            for (int i = 0; i < 4; i++)
                Visuals.quad(edge[i], col, edge[i + 1], col, edge[i + 1].add(0, -0.14, 0), col, edge[i].add(0, -0.14, 0), col);
        }
        Visuals.writeDepth = true;
        Visuals.flush(false);
        Visuals.writeDepth = false;
    }
}
