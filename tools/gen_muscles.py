import re,sys
# Aufruf: python3 tools/gen_muscles.py <react-body-highlighter/src/assets/index.ts> > .../MuscleShapes.kt
src=open(sys.argv[1]).read()
out=[]
for side,name in (('FRONT','anteriorData'),('BACK','posteriorData')):
    block=src[src.index(name):]
    block=block[:block.index('];')]
    for m in re.finditer(r"muscle:\s*MuscleType\.(\w+),\s*svgPoints:\s*\[(.*?)\]",block,re.S):
        mt=m.group(1)
        for pts in re.findall(r"'([^']*)'",m.group(2)):
            nums=[float(x) for x in pts.split()]
            arr=', '.join(f'{v:.2f}f' for v in nums)
            out.append(f'    Shape(BodySide.{side}, "{mt.lower()}", floatArrayOf({arr})),')
print('''package de.fitnesscoach.core.designsystem

/*
 * Muskel-Polygone (Raster 100 × 220) aus "react-body-highlighter" von GV79, MIT-Lizenz
 * (https://github.com/GV79/react-body-highlighter). Siehe docs/CREDITS.md.
 * Erzeugt mit tools/gen_muscles.py – nicht von Hand bearbeiten.
 */
internal class Shape(val side: BodySide, val region: String, val points: FloatArray)

internal val SHAPES: List<Shape> = listOf(''')
print('\n'.join(out))
print(')')
