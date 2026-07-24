package mchorse.bbs_mod.obj;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class OBJParserTest
{
    private static OBJParser parse(String obj) throws Exception
    {
        OBJParser parser = new OBJParser(new ByteArrayInputStream(obj.getBytes(StandardCharsets.UTF_8)), null);

        parser.read();

        return parser;
    }

    /* Negative indices are relative to the elements defined so far (parse-time
     * position), so the two identical "f -1 -2 -3" lines must reference the two
     * different vertex triples defined above each of them. */
    @Test
    public void negativeIndicesResolveRelativeToDefinedVertices() throws Exception
    {
        OBJParser parser = parse(String.join("\n",
            "v 0 0 0",
            "v 1 0 0",
            "v 0 1 0",
            "f -1 -2 -3",
            "v 5 5 5",
            "v 6 5 5",
            "v 5 6 5",
            "f -1 -2 -3"
        ));

        MeshOBJ mesh = parser.compile().get("default").meshes.get(0);

        assertArrayEquals(new float[]
        {
            0F, 1F, 0F, 1F, 0F, 0F, 0F, 0F, 0F,
            5F, 6F, 5F, 6F, 5F, 5F, 5F, 5F, 5F
        }, mesh.posData, 0F);
    }

    /* Positive indices stay 1-based (regression guard for the negative fix). */
    @Test
    public void positiveIndicesAreOneBased() throws Exception
    {
        OBJParser parser = parse(String.join("\n",
            "v 0 0 0",
            "v 1 0 0",
            "v 0 1 0",
            "o thing",
            "f 1 2 3"
        ));

        MeshOBJ mesh = parser.compile().get("thing").meshes.get(0);

        assertArrayEquals(new float[]
        {
            0F, 0F, 0F, 1F, 0F, 0F, 0F, 1F, 0F
        }, mesh.posData, 0F);
    }

    /* A minimal OBJ without any "o"/"g" is valid and must not crash. */
    @Test
    public void facesWithoutAnyGroupFallBackToDefaultMesh() throws Exception
    {
        OBJParser parser = parse(String.join("\n",
            "v 0 0 0",
            "v 1 0 0",
            "v 0 1 0",
            "f 1 2 3"
        ));

        assertEquals(1, parser.objects.size());
        assertEquals("default", parser.objects.get(0).name);
        assertTrue(parser.compile().containsKey("default"));
    }

    /* "vt u" (1D texture coordinate) is valid; V defaults to 0. */
    @Test
    public void oneDimensionalTextureCoordinateDefaultsVToZero() throws Exception
    {
        OBJParser parser = parse(String.join("\n",
            "vt 0.5",
            "vt 0.25 0.75"
        ));

        assertEquals(2, parser.textures.size());
        assertEquals(0.5F, parser.textures.get(0).x);
        assertEquals(0F, parser.textures.get(0).y);
        assertEquals(0.25F, parser.textures.get(1).x);
        assertEquals(0.75F, parser.textures.get(1).y);
    }

    /* Leading whitespace must not hide a directive from the tokenizer. */
    @Test
    public void leadingWhitespaceDoesNotHideDirectives() throws Exception
    {
        OBJParser parser = parse(String.join("\n",
            "  v 0 0 0",
            "\tv 1 0 0",
            "   v 0 1 0",
            "  f 1 2 3"
        ));

        assertEquals(3, parser.vertices.size());
        assertEquals(1, parser.objects.get(0).groups.get(null).size());
    }

    /* Full v/vt/vn triplet resolves across all three arrays; the loader flips V. */
    @Test
    public void faceTripletResolvesPositionTextureAndNormal() throws Exception
    {
        OBJParser parser = parse(String.join("\n",
            "v 0 0 0",
            "v 1 0 0",
            "v 0 1 0",
            "vt 0.1 0.2",
            "vn 0 0 1",
            "o thing",
            "f 1/1/1 2/1/1 3/1/1"
        ));

        MeshOBJ mesh = parser.compile().get("thing").meshes.get(0);

        assertEquals(0.1F, mesh.texData[0]);
        assertEquals(1F - 0.2F, mesh.texData[1]);
        assertEquals(1F, mesh.normData[2]);
    }
}
