/**
 * TECH  -  the encyclopedia: what people can know and make, era by era.  Data only.
 * <p>
 * Nothing here changes during a run. The simulation side (who builds, crafts and
 * learns what, day by day) is in {@code meatbox.build}.
 * <ul>
 *   <li>{@code Units}       "10 x 10 x 5 m (33 x 33 x 16 ft)", and how years are written</li>
 *   <li>{@code Eras}        18 eras from the Lower Palaeolithic to today, and how fast the sim moves through each</li>
 *   <li>{@code Techs}       197 technologies with first known dates and what each one unlocks</li>
 *   <li>{@code Effects}     says what each technology does in the sim, and checks that the later ones all do something</li>
 *   <li>{@code Structures}  houses and profession buildings, with sizes, materials, labour and warmth</li>
 *   <li>{@code Professions} historical trades: era, where they work, what they make</li>
 *   <li>{@code Items}       tools, weapons, armour, clothing, containers, devices; the "kit" the sim crafts</li>
 *   <li>{@code Materials}   stone, wood, fibre, animal, mineral, metal, reagent, medicine, chemical</li>
 *   <li>{@code Animals}     wild and domestic species with mass, density, breeding and danger</li>
 *   <li>{@code Crops}       431 domesticated plants: date, centre, when grown here, yield, kcal; the field rotation</li>
 *   <li>{@code TechCatalogue} writes docs/tech-catalogue.md from all of the above, and checks it</li>
 * </ul>
 * Dates: the first time something is known anywhere in the world, as a calendar
 * year (negative = BCE). Labels as in Config: [src] sourced, [src~] loosely
 * sourced (recalled, not checked against a paper), [guess].
 */
package meatbox.tech;
