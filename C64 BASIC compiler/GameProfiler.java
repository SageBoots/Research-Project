/**
 * GameProfiler
 * ------------
 * Kept so that `java GameProfiler` still works: it runs `java CategoryProfiler`, which
 * builds every category profile and writes category_profiles.md and
 * category_classification.csv.
 *
 * Games is an ordinary category like the others. There is no Game / Not a Game verdict and
 * no separate Games report any more: a program's predicted type is simply the category it
 * fits best (CategoryProfiler.rankCategories), and the Games profile is described in
 * category_profiles.md with the rest.
 */
public class GameProfiler
{
    public static void main(String[] args) throws Exception
    {
        CategoryProfiler.main(args);
    }
}
