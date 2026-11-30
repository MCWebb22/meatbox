/**
 * What illnesses exist and how likely each is.
 *
 * <pre>
 *   Afflictions    the engine: how a condition is described (Aff) and the fast rate tables
 *   Catalogue      the first 270 conditions (physical and mental)
 *   CatalogueGbd   GBD 2021 causes the first catalogue lacked
 *   CatalogueDsm   DSM-5-TR disorders the first catalogue lacked
 *   Risk           the risk channels (CH_xxx): how exposed a person is right now
 *   Coverage       every GBD cause and DSM disorder mapped to its conditions; writes docs/coverage.md
 * </pre>
 *
 * To add an illness: one add(new Aff(...)) line in the right catalogue section.
 */
package meatbox.illness;
