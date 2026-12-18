package com.finora;

import com.finora.FinoraModels.Transaction;
import com.finora.FinoraModels.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Social finance controller. */
@WebServlet({"/app/friends", "/app/split", "/app/subscriptions"})
public class SocialServlet extends HttpServlet {

    private final FinoraDAO dao = new FinoraDAO();
    private final FinoraService service = new FinoraService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            String route = request.getServletPath();

            if ("/app/friends".equals(route)) {
                showFriendsPage(request, response, user);
            } else if ("/app/split".equals(route)) {
                showSplitPage(request, response, user);
            } else if ("/app/subscriptions".equals(route)) {
                showSubscriptionsPage(request, response, user);
            }
        } catch (Exception exception) {
            throw new ServletException("Social finance page could not load: " + exception.getMessage(), exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            String route = request.getServletPath();

            if ("/app/friends".equals(route)) {
                handleFriendsPost(request, response, user);
            } else if ("/app/split".equals(route)) {
                handleSplitPost(request, response, user);
            } else if ("/app/subscriptions".equals(route)) {
                handleSubscriptionsPost(request, response, user);
            }
        } catch (Exception exception) {
            request.setAttribute("error", exception.getMessage());
            doGet(request, response);
        }
    }

    // 1. FRIENDS & CONNECTIONS LOGIC (/app/friends)

    private void showFriendsPage(HttpServletRequest request, HttpServletResponse response, User user)
            throws Exception {
        request.setAttribute("theme", dao.getTheme(user.getId()));
        request.setAttribute("friends", dao.getFriends(user.getId()));
        request.setAttribute("pendingReceived", dao.getPendingReceivedFriendRequests(user.getId()));
        request.setAttribute("pendingSent", dao.getPendingSentFriendRequests(user.getId()));
        request.getRequestDispatcher("/WEB-INF/views/friends.jsp").forward(request, response);
    }

    private void handleFriendsPost(HttpServletRequest request, HttpServletResponse response, User user)
            throws Exception {
        String action = request.getParameter("action");
        String returnTo = request.getParameter("returnTo");

        if ("sendRequest".equals(action)) {
            String targetUsername = request.getParameter("username");
            String message = dao.sendFriendRequest(user.getId(), targetUsername);
            request.setAttribute("message", message);

        } else if ("accept".equals(action)) {
            int requestId = Integer.parseInt(request.getParameter("requestId"));
            boolean accepted = dao.acceptFriendRequest(requestId, user.getId());
            if (accepted) {
                request.setAttribute("message", "Friend request accepted! You are now connected.");
            } else {
                request.setAttribute("error", "Friend request could not be accepted.");
            }

        } else if ("reject".equals(action)) {
            int requestId = Integer.parseInt(request.getParameter("requestId"));
            boolean rejected = dao.rejectFriendRequest(requestId, user.getId());
            if (rejected) {
                request.setAttribute("message", "Friend request rejected.");
            }

        } else if ("cancel".equals(action)) {
            int requestId = Integer.parseInt(request.getParameter("requestId"));
            dao.cancelSentFriendRequest(requestId, user.getId());
            request.setAttribute("message", "Friend request cancelled.");

        } else if ("remove".equals(action)) {
            int friendId = Integer.parseInt(request.getParameter("friendId"));
            dao.removeFriend(user.getId(), friendId);
            request.setAttribute("message", "Friend removed from your friends list.");
        }

        // If action was triggered from Notifications page, redirect back to notifications
        if ("notifications".equals(returnTo)) {
            String msgParam = "";
            if (request.getAttribute("message") != null) {
                msgParam = "?msg=" + URLEncoder.encode((String) request.getAttribute("message"), StandardCharsets.UTF_8);
            }
            response.sendRedirect(request.getContextPath() + "/app/notifications" + msgParam);
            return;
        }

        showFriendsPage(request, response, user);
    }

    // 2. SPLIT BILLS LOGIC (/app/split)

    private void showSplitPage(HttpServletRequest request, HttpServletResponse response, User user)
            throws Exception {
        request.setAttribute("theme", dao.getTheme(user.getId()));
        request.setAttribute("friends", dao.getFriends(user.getId()));
        request.setAttribute("groups", dao.getGroupNames(user.getId()));
        request.setAttribute("groupOptions", dao.getGroupOptions(user.getId()));
        request.setAttribute("savedFriendAccounts", dao.getSavedFriendAccounts(user.getId()));
        request.setAttribute("expenses", dao.getExpenses(user.getId()));
        request.setAttribute("pendingShares", dao.getPendingShares(user.getId()));
        request.setAttribute("receivedSplits", dao.getReceivedSplits(user.getId()));
        request.getRequestDispatcher("/WEB-INF/views/split.jsp").forward(request, response);
    }

    private void handleSplitPost(HttpServletRequest request, HttpServletResponse response, User user)
            throws Exception {
        String action = request.getParameter("action");

        if ("markPaid".equals(action)) {
            int shareId = Integer.parseInt(request.getParameter("shareId"));
            int payerId = dao.getPayerId(shareId);
            if (!dao.markSharePaid(user.getId(), shareId)) {
                throw new IllegalArgumentException("This share is already paid or was not found.");
            }
            if (payerId > 0) {
                dao.addNotification(payerId, user.getFullName() + " marked their split payment as paid.");
            }
            response.sendRedirect(request.getContextPath() + "/app/split?paid=1");
            return;

        } else if ("saveSplit".equals(action)) {
            saveSplitBill(request, user);

        } else if ("sendFriendRequest".equals(action)) {
            String message = dao.sendFriendRequest(user.getId(), request.getParameter("friendUsername"));
            request.setAttribute("message", message);

        } else if ("group".equals(action)) {
            saveFriendGroup(request, user);

        } else if ("removeFriend".equals(action)) {
            int groupId = Integer.parseInt(request.getParameter("groupId"));
            int friendUserId = Integer.parseInt(request.getParameter("friendUserId"));
            dao.removeFriendFromGroup(user.getId(), groupId, friendUserId);

        } else if ("calculate".equals(action)) {
            double amount = AppUtil.readPositiveAmount(request.getParameter("amount"));
            int people = Integer.parseInt(request.getParameter("people"));
            request.setAttribute("shares", service.equalShares(amount, people));
        }

        showSplitPage(request, response, user);
    }

    /** Saves a shared bill split among selected friends or usernames */
    private void saveSplitBill(HttpServletRequest request, User user) throws Exception {
        double amount = AppUtil.readPositiveAmount(request.getParameter("amount"));
        if (amount < 0) throw new IllegalArgumentException("Enter a valid total amount.");
        if (!AppUtil.hasText(request.getParameter("title")) || !AppUtil.hasText(request.getParameter("groupName"))
                || !AppUtil.hasText(request.getParameter("paidBy"))) {
            throw new IllegalArgumentException("Enter a group name, expense title and payer.");
        }

        int transactionId = readOptionalTransactionId(request, user);
        if (transactionId > 0) {
            amount = dao.getTransaction(user.getId(), transactionId).getAmount();
        }

        List<String> usernames = splitAndTrim(request.getParameter("peopleUsernames"));
        List<String> guestNames = splitAndTrim(request.getParameter("peopleNames"));
        List<Integer> memberIds = new ArrayList<>();
        List<String> resolvedPhones = new ArrayList<>();
        List<String> resolvedPeople = new ArrayList<>();

        // Resolve registered FINORA users by username
        for (String u : usernames) {
            User friend = dao.findUserByUsername(u);
            if (friend == null) throw new IllegalArgumentException("Username not found: @" + u.replace("@", ""));
            if (friend.getId() == user.getId()) throw new IllegalArgumentException("You cannot split with yourself twice.");
            if (memberIds.contains(friend.getId())) throw new IllegalArgumentException("Duplicate participant: @" + u.replace("@", ""));

            memberIds.add(friend.getId());
            resolvedPhones.add(friend.getPhone());
            resolvedPeople.add(friend.getFullName());
        }

        // Add guest/name-only participants
        for (String guest : guestNames) {
            if (AppUtil.hasText(guest)) {
                memberIds.add(0);
                resolvedPhones.add(null);
                resolvedPeople.add(guest.trim());
            }
        }

        // Option to include owner in the split
        if ("yes".equals(request.getParameter("includeMe"))) {
            resolvedPeople.add(user.getFullName());
            resolvedPhones.add(user.getPhone());
            memberIds.add(user.getId());
        }

        if (resolvedPeople.isEmpty()) {
            throw new IllegalArgumentException("Add at least one friend username or participant.");
        }

        // Calculate individual shares (Equal or Manual)
        List<Double> shares;
        if ("manual".equals(request.getParameter("splitType"))) {
            shares = service.manualShares(resolvedPeople.size(), request.getParameter("shares"), amount);
        } else {
            shares = service.equalShares(amount, resolvedPeople.size());
        }

        // Save in SQLite
        dao.saveSplit(user.getId(), request.getParameter("title"), amount, request.getParameter("paidBy"),
                request.getParameter("date"), resolvedPeople, shares, memberIds, resolvedPhones,
                request.getParameter("groupName"), transactionId);

        // Notify registered members
        int sent = 0;
        for (int i = 0; i < memberIds.size(); i++) {
            if (memberIds.get(i) > 0 && memberIds.get(i) != user.getId() && !resolvedPeople.get(i).equalsIgnoreCase(request.getParameter("paidBy"))) {
                dao.addNotification(memberIds.get(i), "You owe ₹" + String.format("%.2f", shares.get(i))
                        + " to " + request.getParameter("paidBy") + " for " + request.getParameter("title") + ".");
                sent++;
            }
        }
        request.setAttribute("message", "Split saved. Sent notifications to " + sent + " registered friend(s).");
    }

    /** Creates a named group of friends for future bill splitting */
    private void saveFriendGroup(HttpServletRequest request, User user) throws Exception {
        List<String> usernames = splitAndTrim(request.getParameter("friendUsernames"));
        if (usernames.isEmpty()) throw new IllegalArgumentException("Add at least one FINORA username to the group.");

        List<User> friendsToAdd = new ArrayList<>();
        List<Integer> addedIds = new ArrayList<>();
        for (String username : usernames) {
            User friend = dao.findUserByUsername(username);
            if (friend == null) throw new IllegalArgumentException("Username not found: @" + username.replace("@", ""));
            if (friend.getId() == user.getId()) throw new IllegalArgumentException("You cannot add yourself to your group.");
            if (addedIds.contains(friend.getId())) throw new IllegalArgumentException("Duplicate friend in this group.");
            friendsToAdd.add(friend);
            addedIds.add(friend.getId());
        }

        int groupId = dao.createGroup(user.getId(), request.getParameter("groupName"));
        for (User friend : friendsToAdd) {
            dao.addFriend(user.getId(), groupId, friend.getId(), friend.getFullName());
        }
        request.setAttribute("message", "Friend group saved successfully.");
    }

    // 3. SUBSCRIPTION SPLITTER LOGIC (/app/subscriptions)

    private void showSubscriptionsPage(HttpServletRequest request, HttpServletResponse response, User user)
            throws Exception {
        request.setAttribute("theme", dao.getTheme(user.getId()));
        request.setAttribute("friends", dao.getFriends(user.getId()));
        request.setAttribute("customPlatforms", dao.getCustomPlatforms(user.getId()));
        request.setAttribute("groups", dao.getGroupNames(user.getId()));
        request.setAttribute("subscriptions", dao.getOwnedSubscriptions(user.getId()));
        request.setAttribute("memberSubscriptions", dao.getMemberSubscriptions(user.getId()));

        String details = request.getParameter("details");
        if (details != null && !details.isBlank()) {
            int subId = Integer.parseInt(details);
            request.setAttribute("detailMembers", dao.getSubscriptionMembers(user.getId(), subId));
            request.setAttribute("history", dao.getSubscriptionHistory(user.getId(), subId));
            request.setAttribute("detailSubscriptionId", subId);
        }
        request.getRequestDispatcher("/WEB-INF/views/subscriptions.jsp").forward(request, response);
    }

    private void handleSubscriptionsPost(HttpServletRequest request, HttpServletResponse response, User user)
            throws Exception {
        String action = request.getParameter("action");

        if ("save".equals(action)) {
            saveSubscription(request, user);

        } else if ("sendFriendRequest".equals(action)) {
            String msg = dao.sendFriendRequest(user.getId(), request.getParameter("friendUsername"));
            request.setAttribute("message", msg);

        } else if ("notify".equals(action)) {
            int subId = Integer.parseInt(request.getParameter("subscriptionId"));
            String memVal = request.getParameter("memberId");
            int memId = (memVal != null && !memVal.isBlank()) ? Integer.parseInt(memVal) : 0;
            int[] res = dao.sendSubscriptionReminders(user.getId(), subId, memId);
            request.setAttribute("message", "Reminders: " + res[0] + " sent, " + res[1] + " skipped, " + res[2] + " already paid.");

        } else if ("claim".equals(action)) {
            int memberId = Integer.parseInt(request.getParameter("memberId"));
            if (!dao.claimSubscriptionPayment(user.getId(), memberId)) {
                throw new IllegalArgumentException("This payment cannot be reported again.");
            }
            request.setAttribute("message", "Payment claim submitted to subscription owner for confirmation.");

        } else if ("confirm".equals(action)) {
            int memberId = Integer.parseInt(request.getParameter("memberId"));
            if (!dao.decideSubscriptionPayment(user.getId(), memberId, true)) {
                throw new IllegalArgumentException("There is no pending payment claim to confirm.");
            }
            request.setAttribute("message", "Payment confirmed. Reimbursement transaction created.");

        } else if ("reject".equals(action)) {
            int memberId = Integer.parseInt(request.getParameter("memberId"));
            if (!dao.decideSubscriptionPayment(user.getId(), memberId, false)) {
                throw new IllegalArgumentException("There is no pending payment claim to reject.");
            }
            request.setAttribute("message", "Payment claim rejected.");

        } else if ("markNamePaid".equals(action)) {
            int memberId = Integer.parseInt(request.getParameter("memberId"));
            dao.markNameOnlySubscriptionPaid(user.getId(), memberId);
            dao.decideSubscriptionPayment(user.getId(), memberId, true);
            request.setAttribute("message", "Guest participant marked paid.");

        } else if ("delete".equals(action)) {
            dao.deleteSubscription(user.getId(), Integer.parseInt(request.getParameter("subscriptionId")));
            request.setAttribute("message", "Subscription record deleted.");
        }

        showSubscriptionsPage(request, response, user);
    }

    /** Creates and saves a shared subscription plan */
    private void saveSubscription(HttpServletRequest request, User owner) throws Exception {
        String platform = request.getParameter("platform");
        if ("CUSTOM".equals(platform)) platform = request.getParameter("customPlatform");
        if (!AppUtil.hasText(platform) || !AppUtil.hasText(request.getParameter("planName"))) {
            throw new IllegalArgumentException("Enter platform and plan name.");
        }
        double cost = AppUtil.readPositiveAmount(request.getParameter("cost"));
        if (cost < 0) throw new IllegalArgumentException("Enter a positive subscription price.");
        String nextDate = request.getParameter("nextDate");
        if (!AppUtil.hasText(nextDate)) throw new IllegalArgumentException("Choose next renewal date.");

        List<String> names = new ArrayList<>();
        List<String> phones = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();

        if ("count".equals(request.getParameter("participantMode"))) {
            int count = Integer.parseInt(request.getParameter("peopleCount"));
            if (count < 1 || count > 20) throw new IllegalArgumentException("Choose between 1 and 20 participants.");
            names.add(owner.getFullName()); phones.add(owner.getPhone()); ids.add(owner.getId());
            for (int i = 2; i <= count; i++) {
                names.add("Participant " + i); phones.add(""); ids.add(0);
            }
        } else {
            List<String> usernames = splitAndTrim(request.getParameter("memberUsernames"));
            List<String> guestNames = splitAndTrim(request.getParameter("memberNames"));

            Set<Integer> duplicateCheck = new HashSet<>();
            for (String rawUser : usernames) {
                String u = rawUser.trim();
                if (u.isEmpty()) continue;
                if (u.startsWith("@")) u = u.substring(1);
                User member = dao.findUserByUsername(u);
                if (member == null) throw new IllegalArgumentException("Username not found: @" + u);
                if (member.getId() == owner.getId()) continue;
                if (!duplicateCheck.add(member.getId())) throw new IllegalArgumentException("Duplicate participant: @" + member.getUsername());

                names.add(member.getFullName());
                phones.add(member.getPhone());
                ids.add(member.getId());
            }

            for (String guest : guestNames) {
                if (AppUtil.hasText(guest)) {
                    names.add(guest.trim());
                    phones.add("");
                    ids.add(0);
                }
            }

            if (names.isEmpty()) throw new IllegalArgumentException("Select at least one friend or add a participant.");
            names.add(owner.getFullName());
            phones.add(owner.getPhone());
            ids.add(owner.getId());
        }

        List<Double> shares = service.equalShares(cost, names.size());
        if ("CUSTOM".equals(request.getParameter("platform"))) {
            dao.saveCustomPlatform(owner.getId(), platform.trim());
        }

        dao.saveSubscription(owner.getId(), platform.trim(), request.getParameter("planName").trim(),
                cost, request.getParameter("frequency"), nextDate, names, ids, phones, shares);

        request.setAttribute("message", "Subscription saved! ₹" + String.format("%.2f", cost) + " expense added to Transactions.");
    }

    // UTILITY METHODS

    private int readOptionalTransactionId(HttpServletRequest request, User user) throws Exception {
        String val = request.getParameter("transactionId");
        if (val == null || val.isBlank()) return 0;
        int id = Integer.parseInt(val);
        Transaction tx = dao.getTransaction(user.getId(), id);
        if (tx == null || !"EXPENSE".equals(tx.getType())) {
            throw new IllegalArgumentException("Choose a valid saved expense.");
        }
        return id;
    }

    private List<String> splitAndTrim(String text) {
        List<String> list = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return list;
        String[] parts = text.split(",");
        for (String p : parts) {
            if (!p.trim().isEmpty()) list.add(p.trim());
        }
        return list;
    }

    private User currentUser(HttpServletRequest request) {
        return (User) request.getSession().getAttribute("user");
    }
}
