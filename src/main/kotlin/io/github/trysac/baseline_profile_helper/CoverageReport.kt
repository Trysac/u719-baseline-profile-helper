package io.github.trysac.baseline_profile_helper

/**
 * How much of a jar is covered by a baseline profile, aggregated by package.
 *
 * @property coveredClasses number of classes matched by at least one rule
 * @property coveredMethods number of methods matched by at least one method rule
 * @property byPackage covered class/method counts grouped by package name
 * @property deadRules rules that did not match any class or method
 */
public data class CoverageReport(
    public val coveredClasses: Int,
    public val coveredMethods: Int,
    public val byPackage: List<PackageCoverage>,
    public val deadRules: List<ProfileRule>,
) {
    /**
     * Coverage counts for one package.
     *
     * @property packageName the package name with `/` separators, or empty for the default package
     * @property coveredClasses number of covered classes in the package
     * @property coveredMethods number of covered methods in the package
     */
    public data class PackageCoverage(
        public val packageName: String,
        public val coveredClasses: Int,
        public val coveredMethods: Int,
    )
}
