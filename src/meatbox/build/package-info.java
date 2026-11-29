/**
 * BUILD  -  what people make of the world: water, materials, kit, houses, workplaces, knowledge.
 * <p>
 * The catalogue of what CAN exist is {@code meatbox.tech}; this package is what DOES
 * happen, day by day. All state lives in World (so the fingerprint test sees it);
 * these classes only hold the rules. None of them draws random numbers except
 * {@code Water.carveRiver} when the world is made.
 * <ul>
 *   <li>{@code Water}      the river, the camp's water store, drinking, thirst, fetching</li>
 *   <li>{@code Gathering}  one day of gathering wood-free materials (stone, fibre, clay, ore), and hides and bones from foraging</li>
 *   <li>{@code Crafting}   the kit (axes, vessels, diggers, hunting gear, clothes): wear, what to make next, making it</li>
 *   <li>{@code Settlement} buildings: projects, building work, decay, who lives and works where, warmth of a home</li>
 *   <li>{@code Research}   the tribe's technology year moving forward, learning techs in date order</li>
 * </ul>
 */
package meatbox.build;
