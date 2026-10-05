#version 150 compatibility

out vec4 vertexColor;
out vec2 texCoord0;

void main()
{
    gl_Position = gl_ProjectionMatrix * gl_ModelViewMatrix * gl_Vertex;
    vertexColor = gl_Color;
    texCoord0 = gl_MultiTexCoord0.xy;
}
