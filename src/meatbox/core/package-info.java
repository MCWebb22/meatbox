/**
 * The heart of the sim: all state, the daily loop, and every tuning number.
 *
 * <pre>
 *   Config     every tuning number and the units they use
 *   World      ALL state: the map and every person (one array per field)
 *   Sim        one day for the whole world (weather, land, fire, store, people, births)
 *   PersonDay  one day for one person, in 9 named steps
 *   Rng        the random number generator (same seed = same world)
 * </pre>
 */
package meatbox.core;
