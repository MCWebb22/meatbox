/**
 * The Dwarf Fortress style camp map (--camp). Like everything in ui, it only READS the world.
 *
 * <pre>
 *   Glyphs      the key: every kind of thing, its character, colour and group; the clarity rules
 *   Cp437       the IBM PC character set the glyphs are drawn from (every font has it)
 *   CampMap     one 500 m world tile at 1 m per cell, built in layers; addLayer() for other parts
 *   CampGround  the land layer: grass, woods, water, fields and orchards from the world tiles
 *   CampLayers  the standard layers: buildings, pens and herds, stores, wildlife, people
 *   CampView    the window (map, on-screen key, world view), --camp-snapshot PNG, --camp-text
 * </pre>
 */
package meatbox.ui.ascii;
