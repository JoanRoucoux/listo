package com.roucoux.listo.domain.service;

import com.roucoux.listo.domain.model.ListItem;
import com.roucoux.listo.domain.model.Share;
import com.roucoux.listo.domain.port.out.ListRecipeRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

final class ShareLowering {

    private ShareLowering() {}

    static void lower(ListRecipeRepositoryPort listRecipes, UUID listId, ListItem item) {
        List<Share> shares = sharesOf(listRecipes, listId, item);
        long brought = total(shares);
        if (brought <= item.quantity()) {
            return;
        }
        write(listRecipes, item, shares, apportioned(shares, item.quantity(), brought));
    }

    static void rescale(ListRecipeRepositoryPort listRecipes, UUID listId, ListItem item, int previousQuantity) {
        List<Share> shares = sharesOf(listRecipes, listId, item);
        if (shares.isEmpty()) {
            return;
        }
        long brought = total(shares);
        long scaled = Math.min(item.quantity(), brought * item.quantity() / previousQuantity);
        boolean everyRecipeFits = item.quantity() >= shares.size();
        long target = everyRecipeFits ? Math.max(scaled, shares.size()) : scaled;
        int[] parts = apportioned(shares, target, brought);
        if (everyRecipeFits) {
            giveEveryRecipeOne(parts);
        }
        write(listRecipes, item, shares, parts);
    }

    static Set<UUID> recipesOn(ListRecipeRepositoryPort listRecipes, UUID listId) {
        return listRecipes.findShares(listId).stream().map(Share::recipeId).collect(Collectors.toSet());
    }

    private static List<Share> sharesOf(ListRecipeRepositoryPort listRecipes, UUID listId, ListItem item) {
        return listRecipes.findShares(listId).stream()
                .filter(share -> share.itemId().equals(item.id()))
                .sorted(Comparator.comparing(Share::recipeId))
                .toList();
    }

    private static long total(List<Share> shares) {
        return shares.stream().mapToLong(Share::quantity).sum();
    }

    private static int[] apportioned(List<Share> shares, long target, long brought) {
        int[] parts = shares.stream()
                .mapToInt(share -> (int) (share.quantity() * target / brought))
                .toArray();
        long left = target - IntStream.of(parts).sum();
        IntStream.range(0, parts.length)
                .boxed()
                .sorted(Comparator.comparingLong(
                                (Integer index) -> shares.get(index).quantity() * target % brought)
                        .reversed())
                .limit(left)
                .forEach(index -> parts[index]++);
        return parts;
    }

    private static void giveEveryRecipeOne(int[] parts) {
        for (int index = 0; index < parts.length; index++) {
            if (parts[index] == 0) {
                int largest = IntStream.range(0, parts.length)
                        .boxed()
                        .max(Comparator.comparingInt(other -> parts[other]))
                        .orElseThrow();
                parts[largest]--;
                parts[index]++;
            }
        }
    }

    private static void write(ListRecipeRepositoryPort listRecipes, ListItem item, List<Share> shares, int[] parts) {
        for (int index = 0; index < parts.length; index++) {
            Share share = shares.get(index);
            if (parts[index] == 0) {
                listRecipes.deleteShare(item.id(), share.recipeId());
            } else {
                listRecipes.saveShare(new Share(item.id(), share.recipeId(), parts[index]));
            }
        }
    }
}
