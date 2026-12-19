package dev.sanjay.blockledger;

import dev.sanjay.blockledger.model.Counters;
import java.util.Arrays;
import java.util.List;

final class FreezeOddities {
    private record Extra(String id, String title, String icon, String unit, long divisor, String early, String late, String sources) {}
    private static final List<Extra> CARDS = List.of(
        new Extra("warming", "Global Warming", "ice", "ice blocks mined", 1, "A polar bear is disappointed.", "The glacier filed a complaint.", "mined:ice mined:packed_ice mined:blue_ice mined:brittle_ice"),
        new Extra("fridge", "Human Refrigerator", "clock", "seconds in Ice Caves", 20, "You have become frozen food.", "The freezer is your mailing address.", "custom:ledger_ice_ticks"),
        new Extra("distributor", "Ice Cube Distributor", "ice_ball", "Ice Balls used", 1, "Free ice. Delivered at high velocity.", "Wholesale orders now open.", "used:ice_ball"),
        new Extra("customer", "Frostbite Favorite Customer", "ice_crystal", "deaths to Frostbite", 1, "They recognize you now.", "Your usual table is ready.", "killed_by:frostbite"),
        new Extra("calcite", "Calcite Addiction", "calcite", "calcite mined", 1, "That will tile a bathroom.", "The village wants matching bathrooms.", "mined:calcite"),
        new Extra("winter_build", "Winter Construction Company", "packed_ice_bricks", "winter bricks crafted", 1, "The foreman recommends gloves.", "No central heating in the contract.", "crafted:packed_ice_bricks crafted:snow_bricks"),
        new Extra("slipper", "Professional Slipper", "blue_ice", "metres on ice", 100, "Stopping remains optional.", "The ice claims it was intentional.", "custom:ledger_ice_surface_cm"),
        new Extra("snowman", "Unpaid Snowman", "snow_block", "snow blocks and bricks crafted", 1, "Still waiting for a carrot.", "The snowmen want an org chart.", "crafted:snow_block crafted:snow_bricks"),
        new Extra("cold_feet", "Cold Feet", "leather_boots", "seconds on ice without boots", 20, "The boots could have helped.", "The toes have tenure.", "custom:ledger_bare_ice_ticks"),
        new Extra("cave_commute", "Scenic Detour", "compass", "metres in Ice Caves", 100, "It looked closer on the map.", "The map has applied for overtime.", "custom:ledger_ice_cm"),
        new Extra("crystal", "Understated Decor", "ice_crystal", "Ice Crystals mined", 1, "One tastefully placed crystal.", "The hallway is now a chandelier.", "mined:ice_crystal"),
        new Extra("flurry", "Repeat Track", "music_disc_flurry", "Flurry discs picked up", 1, "Side A is cold.", "The neighbors know every note.", "picked_up:music_disc_flurry"),
        new Extra("fish", "Wet Paperwork", "fishing_rod", "fish caught", 1, "The fish declined to comment.", "You may be running a fishery.", "custom:fish_caught"),
        new Extra("livestock", "Farm Administration", "wheat", "animals bred", 1, "Keep this receipt for your records.", "The sheep demand an org chart.", "custom:animals_bred"),
        new Extra("forms", "Incident Reports", "skeleton_skull", "deaths recorded", 1, "There is a form for that.", "The forms have their own filing cabinet.", "custom:deaths"),
        new Extra("skeleton", "Arrow Return Policy", "arrow", "skeletons defeated", 1, "Returns accepted without the original bow.", "The warehouse needs more bone bins.", "killed:skeleton"),
        new Extra("beet", "Beet Department", "beetroot", "beetroot picked up", 1, "Someone has to eat it.", "You have cornered the beet market.", "picked_up:beetroot"),
        new Extra("water", "Underwater Office", "water_bucket", "metres swum", 100, "The desk is still damp.", "The office is now a lake.", "custom:swim_one_cm"),
        new Extra("discount", "Bulk Discount", "emerald", "villager trades", 1, "The villager remembers your face.", "You have your own checkout lane.", "custom:traded_with_villager"),
        new Extra("torches", "Lighting Department", "torch", "torches crafted", 1, "A small improvement in visibility.", "The cave can be seen from space.", "crafted:torch")
    );

    static void append(List<Oddities.Card> cards, Counters.Snapshot values) {
        for (Extra card : CARDS) {
            var keys = Arrays.stream(card.sources.split(" ")).map(source -> {
                String[] parts = source.split(":");
                return StatCatalog.key(parts[0], parts[1]);
            }).toList();
            long amount = keys.stream().mapToLong(values::get).sum() / card.divisor;
            if (amount > 0) cards.add(new Oddities.Card(card.id, card.title, "minecraft:" + card.icon,
                "%,d %s. %s".formatted(amount, card.unit, amount >= 64 ? card.late : card.early), keys));
        }
    }
}