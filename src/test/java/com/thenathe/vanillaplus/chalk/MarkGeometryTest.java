package com.thenathe.vanillaplus.chalk;

import com.thenathe.vanillaplus.chalk.mark.MarkGeometry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkGeometryTest {
    private static final BlockPos BLOCK = new BlockPos(10, 64, -5);

    @Test
    void regionsReadLikeChalk() {
        // Top face: north-west corner is 0, south-east is 8.
        assertEquals(0, MarkGeometry.regionAt(new Vec3(10.1, 65, -4.9), BLOCK, Direction.UP));
        assertEquals(8, MarkGeometry.regionAt(new Vec3(10.9, 65, -4.1), BLOCK, Direction.UP));
        // Walls: top row first, columns toward positive X (or Z on east and west walls).
        assertEquals(2, MarkGeometry.regionAt(new Vec3(10.9, 64.9, -5), BLOCK, Direction.NORTH));
        assertEquals(6, MarkGeometry.regionAt(new Vec3(11, 64.1, -4.9), BLOCK, Direction.EAST));
        // A hit exactly on the far edge still counts as the last third.
        assertEquals(8, MarkGeometry.regionAt(new Vec3(11.0, 65, -4.0), BLOCK, Direction.UP));
    }

    @Test
    void everyRotationLaysTheModelOnItsFaceAndPointsAtTheRegion() {
        for (Direction face : Direction.values()) {
            for (int region = 0; region < 9; region++) {
                Quaternionf rotation = MarkGeometry.rotation(face, region);
                Vector3f normal = rotation.transform(new Vector3f(0, 1, 0));
                assertTrue(normal.distance(face.step()) < 1e-4f, face + " " + region + " normal " + normal);
                if (region == 4) {
                    continue;
                }
                boolean corner = region / 3 != 1 && region % 3 != 1;
                Vector3f tip = rotation.transform(corner ? new Vector3f(-1, 0, -1) : new Vector3f(0, 0, -1)).normalize();
                Vector3f expected = expectedDirection(face, region).normalize();
                assertTrue(tip.distance(expected) < 1e-4f, face + " " + region + " tip " + tip + " expected " + expected);
            }
        }
    }

    private static Vector3f expectedDirection(Direction face, int region) {
        int row = region / 3 - 1;
        int column = region % 3 - 1;
        Vector3f rowAxis = face.getAxis() == Direction.Axis.Y ? new Vector3f(0, 0, 1) : new Vector3f(0, -1, 0);
        Vector3f columnAxis = face.getAxis() == Direction.Axis.X ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0);
        return rowAxis.mul(row).add(columnAxis.mul(column));
    }
}
