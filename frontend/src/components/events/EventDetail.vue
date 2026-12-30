<template>
    <div class="event-detail">
        <DetailHeader
            :mode="pageState"
            :title="event?.name"
            :subtitle="event ? format(event?.date) : ''"
            :custom-actions="[
                { label: 'Export texts', action: exportText, accessLevel: 'EDITOR' },
                { label: 'Get playlist', action: navigateToPlaylist, accessLevel: 'EDITOR' },
                { label: 'Missalette', action: navigateToMissalette, accessLevel: 'EDITOR' },
            ]"
            entity="event"
            :saving="saving"
            @edit="edit"
            @delete="remove"
            @cancel-edit="cancelEdit"
            @save="save"
        />

        <div v-if="!loading">
            <div class="event-info m-3 columns">
                <div class="column is-half">
                    <div>
                        <div v-if="pageState != 'view' && draftValues" class="field is-horizontal">
                            <div class="field-label is-normal">
                                <label class="label">Name</label>
                            </div>
                            <div class="field-body">
                                <div class="field" :class="{ static: false }">
                                    <div class="control">
                                        <input
                                            v-model="draftValues.name"
                                            class="input"
                                            type="text"
                                            placeholder="Easter Morning Service"
                                        />
                                    </div>
                                </div>
                            </div>
                        </div>
                        <div v-if="pageState != 'view' && draftValues" class="field is-horizontal">
                            <div class="field-label is-normal">
                                <label class="label">Date</label>
                            </div>
                            <div class="field-body">
                                <div class="field" :class="{ static: false }">
                                    <div class="control">
                                        <input v-model="draftValues.date" class="input" type="date" />
                                    </div>
                                </div>
                            </div>
                        </div>
                        <div v-if="pageState == 'create' && draftValues" class="field is-horizontal">
                            <div class="field-label is-normal">
                                <label class="label">Liturgy</label>
                            </div>
                            <div class="field-body">
                                <div class="field">
                                    <div class="control">
                                        <label class="checkbox">
                                            <input v-model="draftValues.withLiturgy" type="checkbox" />
                                            Create Mass liturgy
                                        </label>
                                    </div>
                                </div>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>
</template>

<script setup lang="ts">
import { useEvents } from "@/application/eventStore";
import { Event } from "@/entities/event";
import { computed, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { isNew } from "@/entities/entity";
import DetailHeader from "../ui/DetailHeader.vue";
import { PageMode } from "@/types";
import { storeToRefs } from "pinia";
import { notNullOrUndefined } from "@/utils";

type DraftEvent = Partial<Event>;

const store = useEvents();
const route = useRoute();
const router = useRouter();

// State
const event = ref<Event>();
const draftValues = ref<DraftEvent | null>(null);
const loading = ref(true);
const saving = ref(false);
const error = ref<string | null>(null);
const pageState = ref<PageMode>();
if (route.name === "NewEvent") {
    draftValues.value = { withLiturgy: true };
    pageState.value = "create";
    loading.value = false;
} else {
    pageState.value = "view";
    const eventId = Number(route.params.id);
    store.get(eventId).then((value) => {
        event.value = value;
        loading.value = false;
    });
}

const { entries: getEntries } = storeToRefs(store);

// Methods
const format = (date: Date) => new Date(date).toLocaleDateString();

const save = async () => {
    saving.value = true;
    let newEvent = draftValues.value as Event;
    if (!newEvent) return;

    const isNewEvent = isNew(newEvent);
    if (!newEvent.name && !newEvent.date) {
        error.value = "Either Name or Date is required";
        saving.value = false;
        return;
    } else {
        error.value = null;
    }

    if (!newEvent.name) newEvent.name = new Date(newEvent.date).toLocaleDateString();

    newEvent = await store.save(newEvent);
    pageState.value = "view";
    saving.value = false;
    event.value = newEvent;
    draftValues.value = null;
    if (isNewEvent) {
        await router.push({
            name: "Event",
            params: { id: newEvent.id },
        });
    }
};

const edit = () => {
    draftValues.value = event.value as DraftEvent;
    pageState.value = "edit";
};

const cancelEdit = () => {
    draftValues.value = null;
    pageState.value = "view";
};

const remove = () => {
    if (event.value) store.delete(event.value).then(() => router.push({ path: "/planning/upcoming" }));
};

const exportText = () => {
    const link = router.resolve({
        name: "Export",
        params: { id: event.value?.id },
    });
    window.open(link.href, "_blank");
};

const navigateToMissalette = () => {
    router.push({
        name: "EventMissalette",
        params: { id: event.value?.id },
    });
};

const createPlaylistUrl = () => {
    const youtubePrefix = "https://www.youtube.com/watch?v=";
    const entries = computed(() => (event.value?.uri ? getEntries.value(event.value.uri) : []));
    const youtubeIds = entries.value
        .sort((e) => e.sequence)
        .map((e) => e.song?.embedded?.recordingUrl)
        .map((url) => {
            if (url && url.indexOf(youtubePrefix) > -1) {
                return url.substring(youtubePrefix.length);
            } else {
                return null;
            }
        })
        .filter(notNullOrUndefined);
    const baseUrl = "https://www.youtube.com/watch_videos?video_ids=";
    return baseUrl + youtubeIds.join(",");
};

const navigateToPlaylist = () => {
    const link = createPlaylistUrl();
    window.open(link, "_blank");
};
</script>
