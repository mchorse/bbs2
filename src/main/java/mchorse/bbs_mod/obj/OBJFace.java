package mchorse.bbs_mod.obj;

/**
 * Face that holds indices for loading data
 */
public class OBJFace
{
    /**
     * List of idxGroup groups for a face triangle (3 vertices per face).
     */
    public OBJIndexGroup[] idxGroups = new OBJIndexGroup[3];

    /**
     * The counts are the amount of vertices/UVs/normals defined in the file up
     * to this face, which is required to resolve negative (relative) indices.
     */
    public OBJFace(String[] lines, int vertexCount, int textureCount, int normalCount)
    {
        for (int i = 0; i < 3; i++)
        {
            this.idxGroups[i] = this.parseLine(lines[i], vertexCount, textureCount, normalCount);
        }
    }

    /**
     * Parse index group from a string in format of "1/2/3". It can be also
     * "1//3" if the model doesn't provides texture coordinates.
     */
    private OBJIndexGroup parseLine(String line, int vertexCount, int textureCount, int normalCount)
    {
        OBJIndexGroup idxGroup = new OBJIndexGroup();
        String[] lineTokens = line.split("/");
        int length = lineTokens.length;

        idxGroup.idxPos = resolveIndex(lineTokens[0], vertexCount);

        if (length > 1)
        {
            /* It can be empty if the obj does not define text coords */
            String textCoord = lineTokens[1];

            if (!textCoord.isEmpty())
            {
                idxGroup.idxTextCoord = resolveIndex(textCoord, textureCount);
            }

            if (length > 2)
            {
                idxGroup.idxVecNormal = resolveIndex(lineTokens[2], normalCount);
            }
        }

        return idxGroup;
    }

    /**
     * Convert an OBJ index into a 0-based array index. Positive indices are
     * 1-based, while negative indices are relative references counting backwards
     * from the elements defined so far (-1 being the most recently defined one),
     * as per the OBJ specification.
     */
    private static int resolveIndex(String token, int count)
    {
        int index = Integer.parseInt(token);

        return index < 0 ? count + index : index - 1;
    }
}
