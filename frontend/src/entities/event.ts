import { Entity, EntityCollectionRef, EntityRef } from "./entity";
import { Song } from "./song";

export interface Event extends Entity {
    id?: number,
    name: string,
    date: Date,
    entries: EntityCollectionRef<EventEntry>,
    withLiturgy?: boolean
}

export interface EventEntry extends Entity {
    id?: number,
    event?: EntityRef<Event>,
    song?: EntityRef<Song>,
    songTitle?: string;
    label?: string,
    sequence: number
}