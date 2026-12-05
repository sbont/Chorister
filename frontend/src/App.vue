<template>
  <div id="app">
    <Toast />
    <ConfirmPopup group="popups"></ConfirmPopup>
    <ConfirmDialog group="dialogs"></ConfirmDialog>
    <AppHeader v-if="showHeader" />
    <router-view v-slot="{ Component }">
      <template v-if="Component">
        <Suspense>
          <component :is="Component"></component>
          <template #fallback> Loading... </template>
        </Suspense>
      </template>
    </router-view>
  </div>
</template>

<script setup lang="ts">
import { computed, watch } from "vue";
import AppHeader from "./components/ui/AppHeader.vue";
import { useRoute } from "vue-router";
import { storeToRefs } from "pinia";
import { useAuth } from "@/application/authStore";
import Toast from "primevue/toast";
import ConfirmDialog from "primevue/confirmdialog";
import ConfirmPopup from "primevue/confirmpopup";

const route = useRoute();
const showHeader = computed(() => {
  return !route?.meta?.hideHeader;
});

const auth = useAuth();
const { isLoggedIn } = storeToRefs(auth);

// When the session ends (e.g. token expiry with failed silent renew) on a protected
// page, redirect to login. On public pages such as the landing page, stay anonymous.
watch(isLoggedIn, (loggedIn) => {
  if (!loggedIn && route.matched.some((record) => !record.meta?.allowAnonymous)) {
    auth.login().catch((error) => console.error("Login redirect failed:", error));
  }
});
</script>
