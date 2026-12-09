package com.thenathe.vanillaplus.chalk.mark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Where on a face a click landed, and how a mark model is turned to lie on that face.
 *
 * <p>A face is split into a 3 by 3 grid. Rows run top to bottom on walls and north to south on floors
 * and ceilings; columns run toward positive X (or positive Z on east and west walls). The region is
 * {@code row * 3 + column}, so 4 is the middle. Arrows point from the middle toward the clicked edge
 * or corner.
 */
public final class MarkGeometry {
    private MarkGeometry() {
    }

    public static int regionAt(Vec3 hit, BlockPos clicked, Direction face) {
        double x = local(hit.x, clicked.getX());
        double y = local(hit.y, clicked.getY());
        double z = local(hit.z, clicked.getZ());
        double down = 1 - y;
        double row;
        double column;
        switch (face.getAxis()) {
            case Y -> {
                row = z;
                column = x;
            }
            case Z -> {
                row = down;
                column = x;
            }
            default -> {
                row = down;
                column = z;
            }
        }
        return third(row) * 3 + third(column);
    }

    /**
     * The rotation that lays a mark model on {@code face}. Models are drawn lying on the floor of their
     * block, facing up, with the arrow pointing north (toward the top of the texture) and corner arrows
     * pointing north-west.
     */
    public static Quaternionf rotation(Direction face, int region) {
        Vector3f normal = face.step();
        Vector3f rowAxis = rowAxis(face);
        Vector3f columnAxis = columnAxis(face);
        int rowStep = region / 3 - 1;
        int columnStep = region % 3 - 1;

        // "up" is where the top of the texture ends up; "right" is where its right-hand side ends up.
        Vector3f up;
        if (rowStep != 0 && columnStep != 0) {
            // Corner: the texture's top-left must land on the corner, so up and left are its two edges.
            Vector3f rowEdge = new Vector3f(rowAxis).mul(rowStep);
            Vector3f columnEdge = new Vector3f(columnAxis).mul(columnStep);
            Vector3f right = new Vector3f(rowEdge).cross(normal);
            up = right.equals(new Vector3f(columnEdge).negate(), 1.0e-4f) ? rowEdge : columnEdge;
        } else if (rowStep != 0) {
            up = new Vector3f(rowAxis).mul(rowStep);
        } else if (columnStep != 0) {
            up = new Vector3f(columnAxis).mul(columnStep);
        } else {
            // The cross is symmetrical; any edge will do.
            up = new Vector3f(rowAxis).negate();
        }
        Vector3f right = new Vector3f(up).cross(normal);

        // Model axes: right is +X, up (top of texture) is -Z, the face normal is +Y.
        Matrix3f basis = new Matrix3f();
        basis.setColumn(0, right);
        basis.setColumn(1, normal);
        basis.setColumn(2, new Vector3f(up).negate());
        return new Quaternionf().setFromNormalized(basis).normalize();
    }

    /** The direction one row further down the face. */
    private static Vector3f rowAxis(Direction face) {
        return face.getAxis() == Direction.Axis.Y ? new Vector3f(0, 0, 1) : new Vector3f(0, -1, 0);
    }

    /** The direction one column further along the face. */
    private static Vector3f columnAxis(Direction face) {
        return face.getAxis() == Direction.Axis.X ? new Vector3f(0, 0, 1) : new Vector3f(1, 0, 0);
    }

    private static int third(double value) {
        return Math.min(2, Math.max(0, (int) (value * 3)));
    }

    /** The hit's position across the clicked block, 0 to 1 even when it lands right on an edge. */
    private static double local(double hit, int blockStart) {
        return Math.clamp(hit - blockStart, 0.0, 1.0);
    }
}
